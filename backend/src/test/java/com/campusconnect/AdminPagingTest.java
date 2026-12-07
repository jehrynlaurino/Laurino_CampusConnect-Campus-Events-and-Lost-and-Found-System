package com.campusconnect;

import com.campusconnect.user.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:paging;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AdminPagingTest {
    @Autowired UserRepository users;
    @Autowired MockMvc mvc;
    @Autowired PasswordEncoder encoder;

    @Test void stableAdminPagesAndSessionRevocationSurviveReactivation() throws Exception {
        String password = java.util.UUID.randomUUID().toString();
        String hash = encoder.encode(password);
        users.save(new AppUser("Admin","admin@example.test",hash,Role.ADMIN));
        for (int i=1; i<=20; i++) users.save(new AppUser("Member "+i,i+"@example.test",hash,Role.MEMBER));
        var admin = login("admin@example.test",password);
        var member = login("20@example.test",password);
        mvc.perform(get("/api/admin/users").session(admin)).andExpect(status().isOk())
            .andExpect(jsonPath("$",hasSize(20))).andExpect(jsonPath("$[0].email").value("admin@example.test"));
        mvc.perform(get("/api/admin/users?page=1").session(admin)).andExpect(status().isOk())
            .andExpect(jsonPath("$",hasSize(1))).andExpect(jsonPath("$[0].email").value("20@example.test"));
        mvc.perform(get("/api/admin/users?page=-1").session(admin)).andExpect(status().isBadRequest());
        long id=users.findByEmail("20@example.test").orElseThrow().getId();
        for (boolean active: new boolean[]{false,true})
            mvc.perform(patch("/api/admin/users/{id}/status",id).with(csrf()).session(admin)
                .contentType("application/json").content("{\"active\":"+active+"}")).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").session(member)).andExpect(status().isUnauthorized());
    }

    private MockHttpSession login(String email,String password) throws Exception {
        return (MockHttpSession)mvc.perform(post("/api/auth/login").with(csrf()).param("email",email)
                .param("password",password)).andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }
}
