package com.campusconnect.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

public record ApiProblem(Instant timestamp, int status, String code, String message, String path,
                         Map<String,String> fieldErrors, String error) {
    public static ApiProblem of(HttpServletRequest request, HttpStatus status, String message, Map<String,String> fields) {
        return new ApiProblem(Instant.now(), status.value(), status.name(), message, request.getRequestURI(), fields, message);
    }

    public static void write(ObjectMapper json, HttpServletRequest request, HttpServletResponse response,
                             HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), of(request, status, message, Map.of()));
    }
}
