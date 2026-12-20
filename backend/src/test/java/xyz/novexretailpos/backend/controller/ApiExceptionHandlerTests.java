package xyz.novexretailpos.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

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
        assertEquals("DATA_CONFLICT", response.getBody().get("code"));
        assertFalse(response.getBody().toString().contains("Internal database"));
    }

    @Test
    void insufficientStockConflictIncludesMachineReadableCode() {
        ApiExceptionHandler handler = new ApiExceptionHandler();

        var response = handler.handleResponseStatusException(
                new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Insufficient stock for Stage 4 Test Product. Available: 1, requested: 2"
                )
        );

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("INSUFFICIENT_STOCK", response.getBody().get("code"));
        assertTrue(response.getBody().get("error").startsWith("Insufficient stock for "));
    }

    @Test
    void idempotencyKeyReusedConflictIncludesMachineReadableCode() {
        ApiExceptionHandler handler = new ApiExceptionHandler();

        var response = handler.handleResponseStatusException(
                new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This Idempotency-Key was already used with a different sale payload."
                )
        );

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("IDEMPOTENCY_KEY_REUSED", response.getBody().get("code"));
    }

    @Test
    void genericConflictFallsBackToConflictCode() {
        ApiExceptionHandler handler = new ApiExceptionHandler();

        var response = handler.handleResponseStatusException(
                new ResponseStatusException(HttpStatus.CONFLICT, "Sale 12 has already been voided.")
        );

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("CONFLICT", response.getBody().get("code"));
    }
}
