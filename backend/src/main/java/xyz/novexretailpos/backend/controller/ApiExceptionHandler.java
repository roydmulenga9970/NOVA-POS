package xyz.novexretailpos.backend.controller;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleDataIntegrityViolation(
            DataIntegrityViolationException exception
    ) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                Map.of(
                        "error", "A record with conflicting data already exists",
                        "code", "DATA_CONFLICT"
                )
        );
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatusException(
            ResponseStatusException exception
    ) {
        String message = exception.getReason() != null
                ? exception.getReason()
                : exception.getStatusCode().toString();

        if (exception.getStatusCode().value() == HttpStatus.CONFLICT.value()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                    Map.of(
                            "error", message,
                            "code", resolveConflictCode(message)
                    )
            );
        }

        return ResponseEntity.status(exception.getStatusCode()).body(
                Map.of("error", message)
        );
    }

    private String resolveConflictCode(String message) {
        if (message.startsWith("Insufficient stock for ")) {
            return "INSUFFICIENT_STOCK";
        }
        if (message.startsWith("This Idempotency-Key was already used")) {
            return "IDEMPOTENCY_KEY_REUSED";
        }
        return "CONFLICT";
    }
}
