package com.campusconnect.campus;

import com.campusconnect.common.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.TreeMap;

@Component
class CloudImages {
    private final String cloud,key,secret;
    private final RestClient client;
    @org.springframework.beans.factory.annotation.Autowired
    CloudImages(@Value("${CLOUDINARY_CLOUD_NAME:}") String cloud,@Value("${CLOUDINARY_API_KEY:}") String key,
                @Value("${CLOUDINARY_API_SECRET:}") String secret,
                @Value("${CLOUDINARY_CONNECT_TIMEOUT_MS:3000}") int connectMs,
                @Value("${CLOUDINARY_READ_TIMEOUT_MS:7000}") int readMs) {
        this(cloud, key, secret, "https://api.cloudinary.com", connectMs, readMs);
    }

    // The alternative endpoint is injectable only in package-level tests.
    CloudImages(String cloud, String key, String secret, String endpoint, int connectMs, int readMs) {
        if (connectMs <= 0 || readMs <= 0) throw new IllegalArgumentException("Photo timeouts must be positive.");
        this.cloud=cloud; this.key=key; this.secret=secret;
        var factory=new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectMs); factory.setReadTimeout(readMs);
        client=RestClient.builder().requestFactory(factory).baseUrl(endpoint).build();
    }
    void configured() {
        if(cloud.isBlank() || key.isBlank() || secret.isBlank()) throw unavailable();
    }
    private ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"Photo storage is unavailable. Retry the photo after the connection is configured.");
    }
    private ApiException failure(String operation, HttpStatus status, String category, int providerStatus) {
        org.slf4j.LoggerFactory.getLogger(getClass()).warn("provider=Cloudinary operation={} category={} status={} incident={}",
                operation, category, providerStatus, java.util.UUID.randomUUID());
        return new ApiException(status, "Photo storage could not complete the request. Retry the photo later.");
    }

    private JsonNode send(String id,byte[] bytes,String format) {
        configured();
        TreeMap<String,String> fields=new TreeMap<>();
        fields.put("timestamp",Long.toString(Instant.now().getEpochSecond())); fields.put("public_id",id);
        if(bytes!=null) fields.put("overwrite","false");
        else fields.put("invalidate","true");
        String canonical=String.join("&",fields.entrySet().stream().map(e->e.getKey()+"="+e.getValue()).toList());
        var form=new LinkedMultiValueMap<String,Object>(); fields.forEach(form::add); form.add("api_key",key);
        try {
            form.add("signature",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((canonical+secret).getBytes(StandardCharsets.UTF_8))));
        } catch(NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
        if(bytes!=null) form.add("file",new ByteArrayResource(bytes) { @Override public String getFilename() { return "item."+format; } });
        String operation = bytes == null ? "destroy" : "upload";
        try {
            return client.post().uri("/v1_1/{cloud}/image/{op}",cloud,operation)
                .contentType(MediaType.MULTIPART_FORM_DATA).body(form).retrieve().body(JsonNode.class);
        } catch (org.springframework.web.client.RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            HttpStatus response = status == 429 || status >= 500 ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY;
            throw failure(operation, response, "http", status);
        } catch (org.springframework.web.client.RestClientException ex) {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof java.net.SocketTimeoutException) {
                    throw failure(operation, HttpStatus.GATEWAY_TIMEOUT, "timeout", 0);
                }
            }
            if (ex instanceof org.springframework.web.client.ResourceAccessException)
                throw failure(operation, HttpStatus.SERVICE_UNAVAILABLE, "connection", 0);
            throw failure(operation, HttpStatus.BAD_GATEWAY, "response", 0);
        }
    }
    private boolean validDeliveryUrl(String value) {
        try {
            var url = java.net.URI.create(value);
            return "https".equals(url.getScheme()) && url.getHost() != null && url.getRawUserInfo() == null
                    && url.getFragment() == null && value.length() <= 1024;
        } catch (IllegalArgumentException ex) { return false; }
    }
    String upload(String id,byte[] bytes,String format) {
        var result=send(id,bytes,format);
        if(result==null || !id.equals(result.path("public_id").asText()) || !validDeliveryUrl(result.path("secure_url").asText()))
            throw failure("upload", HttpStatus.BAD_GATEWAY, "invalid-response", 0);
        return result.get("secure_url").asText();
    }
    void destroy(String id) {
        var result=send(id,null,null);
        if(result==null || !java.util.Set.of("ok","not found").contains(result.path("result").asText()))
            throw failure("destroy", HttpStatus.BAD_GATEWAY, "invalid-response", 0);
    }
}
