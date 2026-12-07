package com.campusconnect;

import com.campusconnect.auth.*;
import com.campusconnect.user.*;
import java.net.*;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:mailfailure;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
    "spring.mail.host=127.0.0.1","spring.mail.properties.mail.smtp.timeout=250"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MailFailureTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordResetTokenRepository tokens;
    static final ServerSocket server;
    static {
        try { server = new ServerSocket(0,1,InetAddress.getByName("127.0.0.1")); }
        catch (java.io.IOException ex) { throw new ExceptionInInitializerError(ex); }
    }
    @DynamicPropertySource static void port(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.port",server::getLocalPort);
    }
    @AfterAll static void close() throws Exception { server.close(); }

    @Test void stalledSmtpPreservesEarlierTokenAndReturnsGenericAcknowledgment() throws Exception {
        var account=users.save(new AppUser("Member","mail@example.test","unused",Role.MEMBER));
        var previous=tokens.save(new PasswordResetToken(account,"a".repeat(64),Instant.now().plusSeconds(600)));
        var accepted=new CountDownLatch(1);
        Thread.startVirtualThread(()->{
            try (var socket=server.accept()) {
                accepted.countDown();
                socket.setSoTimeout(5000);
                socket.getInputStream().read(); // withhold greeting until the actual SMTP client times out
            } catch (java.io.IOException ignored) { }
        });
        assertEquals(request("unknown@example.test"),request("mail@example.test"));
        assertTrue(accepted.await(1,TimeUnit.SECONDS));
        assertEquals(1,tokens.count());
        assertNull(tokens.findById(previous.getId()).orElseThrow().getUsedAt());
    }
    private String request(String email) throws Exception {
        return mvc.perform(post("/api/auth/forgot-password").with(csrf()).contentType("application/json")
            .content("{\"email\":\""+email+"\"}")).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
    }
}
