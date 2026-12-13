package xyz.novexretailpos.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;

class ApiExceptionHandlerTests {

    @Test
    void databaseConstraintViolationReturnsConflictWithoutExposingDetails() {
        ApiExceptionHandler handler = new ApiExceptionHandler();

        var response = handler.handleDataIntegrityViolation(
                new DataIntegrityViolationException("Internal database constraint details")
        );

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(
                "A record with conflicting data already exists",
                response.getBody().get("error")
        );
        assertFalse(response.getBody().toString().contains("Internal database"));
    }
}
