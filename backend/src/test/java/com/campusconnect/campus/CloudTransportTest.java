package com.campusconnect.campus;

import com.campusconnect.common.ApiException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

class CloudTransportTest {
    private HttpServer server;
    private CloudImages provider;
    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        provider = new CloudImages("fixture","fixture","fixture","http://127.0.0.1:"+server.getAddress().getPort(),1000,250);
    }
    @AfterEach void stop() { server.stop(0); }

    void reply(int code,String body,int delayMs) {
        server.createContext("/", exchange -> {
            try (exchange) {
                exchange.getRequestBody().readAllBytes();
                if (delayMs > 0) {
                    try { Thread.sleep(delayMs); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
                }
                var bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type","application/json");
                exchange.sendResponseHeaders(code,bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
    }
    @ParameterizedTest @CsvSource({"401,502","429,503","503,503"})
    void providerErrorsAreControlledAndRedacted(int upstream,int expected) {
        reply(upstream,"{\"error\":\"private provider diagnostic\"}",0);
        var error=assertThrows(ApiException.class,()->provider.upload("test",new byte[]{1},"png"));
        assertEquals(expected,error.status().value());
        assertFalse(error.getMessage().contains("private provider diagnostic"));
    }
    @Test void slowReadBecomesGatewayTimeout() {
        reply(200,"{}",750);
        assertEquals(504,assertThrows(ApiException.class,()->provider.upload("test",new byte[]{1},"png")).status().value());
    }
    @Test void malformedSuccessCannotCreateMetadata() {
        reply(200,"{\"public_id\":\"other\"}",0);
        assertEquals(502,assertThrows(ApiException.class,()->provider.upload("test",new byte[]{1},"png")).status().value());
    }
    @Test void deleteAcceptsAlreadyAbsentAsset() {
        reply(200,"{\"result\":\"not found\"}",0);
        assertDoesNotThrow(()->provider.destroy("fixture"));
    }
}
