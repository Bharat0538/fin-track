package com.fintrack.common.exception;

import com.fintrack.common.dto.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(BusinessException ex) {
        ErrorResponse response = ErrorResponse.builder()
                .error(ErrorResponse.ErrorDetail.builder()
                        .code(ex.getCode())
                        .message(ex.getMessage())
                        .build())
                .meta(ErrorResponse.Meta.builder()
                        .requestId(UUID.randomUUID().toString()) // TODO: get from MDC context
                        .build())
                .build();
        return ResponseEntity.status(ex.getHttpStatus()).body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException ex) {
        List<Map<String, String>> validationDetails = new ArrayList<>();
        ex.getBindingResult().getFieldErrors().forEach(error -> {
            Map<String, String> entry = new HashMap<>();
            entry.put("field", error.getField());
            entry.put("issue", error.getDefaultMessage());
            validationDetails.add(entry);
        });

        ErrorResponse response = ErrorResponse.builder()
                .error(ErrorResponse.ErrorDetail.builder()
                        .code("VALIDATION_ERROR")
                        .message("Request body validation failed")
                        .details(validationDetails)
                        .build())
                .meta(ErrorResponse.Meta.builder()
                        .requestId(UUID.randomUUID().toString()) // TODO: get from MDC context
                        .build())
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex) {
        ErrorResponse response = ErrorResponse.builder()
                .error(ErrorResponse.ErrorDetail.builder()
                        .code("INTERNAL_ERROR")
                        .message("An unexpected server error occurred.")
                        .build())
                .meta(ErrorResponse.Meta.builder()
                        .requestId(UUID.randomUUID().toString()) // TODO: get from MDC context
                        .build())
                .build();
        // In a real app we'd log the full stack trace securely here
        ex.printStackTrace();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
