package com.campusconnect.campus;

import com.campusconnect.common.ApiException;
import com.campusconnect.user.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:core;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CoreWorkflowTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper json;
    @MockitoBean CloudImages provider;
    private MockHttpSession organizer, secondOrganizer, member, other;

    @BeforeAll void accounts() throws Exception {
        String password=UUID.randomUUID().toString();
        String hash=passwords.encode(password);
        organizer=account(Role.ORGANIZER,"organizer",hash,password);
        secondOrganizer=account(Role.ORGANIZER,"second-organizer",hash,password);
        member=account(Role.MEMBER,"member",hash,password);
        other=account(Role.MEMBER,"other",hash,password);
    }
    private MockHttpSession account(Role role,String alias,String hash,String password) throws Exception {
        String email=alias+"@example.test";
        users.save(new AppUser(alias,email,hash,role));
        return (MockHttpSession)mvc.perform(post("/api/auth/login").with(csrf()).param("email",email)
            .param("password",password)).andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }
    private Map<String,Object> event() {
        var start=OffsetDateTime.now().plusDays(1);
        return new HashMap<>(Map.of("title","Research meeting","description","Student presentations",
            "category","Academic","location","Library","startsAt",start,"endsAt",start.plusHours(2),"capacity",1));
    }
    private Map<String,Object> report() {
        return new HashMap<>(Map.of("title","Missing ID","description","Blue lanyard","type","LOST",
            "category","Identification Cards","location","Library","incidentAt",OffsetDateTime.now().minusHours(1)));
    }
    private ResultActions create(String path,MockHttpSession actor,Map<String,Object> form) throws Exception {
        return mvc.perform(post(path).session(actor).with(csrf()).contentType("application/json").content(json.writeValueAsBytes(form)));
    }
    private long id(ResultActions response) throws Exception {
        return json.readTree(response.andExpect(status().isCreated()).andReturn().getResponse().getContentAsByteArray()).required("id").asLong();
    }
    private String published() throws Exception {
        String path="/api/events/"+id(create("/api/events",organizer,event()));
        mvc.perform(patch(path+"/state").with(csrf()).session(organizer).contentType("application/json")
            .content("{\"action\":\"publish\"}")).andExpect(status().isOk());
        return path;
    }
    private ResultActions reserve(String path,MockHttpSession actor) throws Exception {
        return mvc.perform(post(path+"/registrations").session(actor).with(csrf()));
    }
    @Test void organizerCreatesAndReopensPinnedDraft() throws Exception {
        var body=event(); body.put("latitude",10.295); body.put("longitude",123.881);
        long id=id(create("/api/events",organizer,body));
        mvc.perform(get("/api/events/"+id).session(organizer)).andExpect(status().isOk())
            .andExpect(jsonPath("$.latitude").value(10.295)).andExpect(jsonPath("$.status").value("DRAFT"));
    }
    @Test void invalidEventIncludesFieldErrors() throws Exception {
        var body=event(); body.put("title"," ");
        create("/api/events",organizer,body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.title").exists());
    }
    @Test void invalidDateRangeIsRejected() throws Exception {
        var body=event();body.put("endsAt",body.get("startsAt"));
        create("/api/events",organizer,body).andExpect(status().isBadRequest());
    }
    @Test void signedOutRegistrationListRequiresLogin() throws Exception {
        mvc.perform(get("/api/events/registrations/me")).andExpect(status().isUnauthorized());
    }
    @Test void memberCannotCreateEvents() throws Exception {
        create("/api/events",member,event()).andExpect(status().isForbidden());
    }
    @Test void onlyOwningOrganizerCanEdit() throws Exception {
        String path=published();
        mvc.perform(put(path).session(secondOrganizer).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(event()))).andExpect(status().isForbidden());
    }
    @Test void memberCanRegister() throws Exception {
        String path=published();reserve(path,member).andExpect(status().isOk());
        mvc.perform(get(path).session(member)).andExpect(jsonPath("$.my_registration").value("ACTIVE"));
    }
    @Test void repeatedRegistrationConflicts() throws Exception {
        String path=published();reserve(path,member).andExpect(status().isOk());reserve(path,member).andExpect(status().isConflict());
    }
    @Test void fullEventRejectsNextMember() throws Exception {
        String path=published();reserve(path,member).andExpect(status().isOk());reserve(path,other).andExpect(status().isConflict());
    }
    @Test void simultaneousMembersCannotOverbook() throws Exception {
        String path=published();
        try(var pool=Executors.newFixedThreadPool(2)) {
            var start=new CountDownLatch(1);
            List<Future<Integer>> results=new ArrayList<>();
            for(var actor:List.of(member,other)) results.add(pool.submit(()->{
                start.await(5,TimeUnit.SECONDS);return reserve(path,actor).andReturn().getResponse().getStatus();
            }));
            start.countDown();
            var statuses=new ArrayList<Integer>();
            for(var result:results) statuses.add(result.get(10,TimeUnit.SECONDS));
            Collections.sort(statuses);assertEquals(List.of(200,409),statuses);
        }
        mvc.perform(get(path)).andExpect(jsonPath("$.registered").value(1));
    }
    @Test void memberCanSubmitAndReadReport() throws Exception {
        long id=id(create("/api/reports",member,report()));
        mvc.perform(get("/api/reports/"+id)).andExpect(status().isOk()).andExpect(jsonPath("$.location").value("Library"));
    }
    @Test void invalidReportTypeOrCategoryIsRejected() throws Exception {
        var body=report();body.put("type","OTHER");create("/api/reports",member,body).andExpect(status().isBadRequest());
        body=report();body.put("category","Unknown");create("/api/reports",member,body).andExpect(status().isBadRequest());
    }
    @Test void foreignReportEditsAreDenied() throws Exception {
        long id=id(create("/api/reports",member,report()));
        mvc.perform(put("/api/reports/"+id).with(csrf()).session(other).contentType("application/json")
            .content(json.writeValueAsBytes(report()))).andExpect(status().isForbidden());
    }
    @Test void reportRejectsPartialCoordinatesAndEventRejectsOutsideCoordinates() throws Exception {
        var item=report();item.put("latitude",10.295);create("/api/reports",member,item).andExpect(status().isBadRequest());
        var draft=event();draft.put("latitude",0);draft.put("longitude",0);create("/api/events",organizer,draft).andExpect(status().isBadRequest());
    }
    @Test void invalidPhotosNeverReachStorage() throws Exception {
        long id=id(create("/api/reports",member,report()));
        for(byte[] bytes:List.of(new byte[]{1,2},new byte[5*1024*1024+1])) {
            mvc.perform(multipart("/api/reports/"+id+"/images").file("file",bytes).with(csrf()).session(member))
                .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(provider);
    }
    @Test void uploadTimeoutReturns504AndPreservesReport() throws Exception {
        long id=id(create("/api/reports",member,report()));
        var png=new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),"png",png);
        when(provider.upload(anyString(),any(),eq("png"))).thenThrow(new ApiException(HttpStatus.GATEWAY_TIMEOUT,"Retry later."));
        mvc.perform(multipart("/api/reports/"+id+"/images").file("file",png.toByteArray()).with(csrf()).session(member))
            .andExpect(status().isGatewayTimeout()).andExpect(jsonPath("$.code").value("GATEWAY_TIMEOUT"));
        mvc.perform(get("/api/reports/"+id)).andExpect(jsonPath("$.images").isEmpty()).andExpect(jsonPath("$.location").value("Library"));
    }
}
