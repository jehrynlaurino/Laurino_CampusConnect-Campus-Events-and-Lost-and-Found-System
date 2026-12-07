package com.campusconnect.common;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class ApiErrorHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiProblem> invalid(MethodArgumentNotValidException ex, HttpServletRequest request) {
        var fields = new TreeMap<String,String>();
        ex.getBindingResult().getFieldErrors().forEach(e -> fields.putIfAbsent(e.getField(), e.getDefaultMessage()));
        var first = fields.firstEntry();
        String message = first == null ? "Check the submitted fields." : first.getKey() + ": " + first.getValue();
        return ResponseEntity.badRequest().body(ApiProblem.of(request, HttpStatus.BAD_REQUEST, message, fields));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiProblem> handle(Exception ex, HttpServletRequest request) {
        HttpStatus status;
        String message;
        if (ex instanceof ApiException api) {
            status = api.status(); message = api.getMessage();
        } else if (ex instanceof MaxUploadSizeExceededException) {
            status = HttpStatus.PAYLOAD_TOO_LARGE; message = "Choose a photo up to 5 MB.";
        } else if (ex instanceof AccessDeniedException) {
            status = HttpStatus.FORBIDDEN; message = "You do not have permission to access this resource.";
        } else if (ex instanceof DataIntegrityViolationException) {
            status = HttpStatus.CONFLICT; message = "The change conflicts with an existing record.";
        } else if (ex instanceof HttpMessageNotReadableException || ex instanceof MethodArgumentTypeMismatchException) {
            status = HttpStatus.BAD_REQUEST; message = "Invalid request data.";
        } else if (ex instanceof ErrorResponse error) {
            status = HttpStatus.valueOf(error.getStatusCode().value()); message = status.getReasonPhrase();
        } else {
            status = HttpStatus.INTERNAL_SERVER_ERROR; message = "The request could not be completed.";
            org.slf4j.LoggerFactory.getLogger(getClass()).error("Request failed: {}", ex.getClass().getSimpleName());
        }
        var response = ResponseEntity.status(status);
        if (ex instanceof ErrorResponse error) response.headers(error.getHeaders());
        return response.body(ApiProblem.of(request, status, message, Map.of()));
    }
}
