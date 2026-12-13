package xyz.novexretailpos.backend.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class BusinessContextTests {

    private final BusinessContext context = new BusinessContext();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(String subject, String type, Object businessId) {
        Jwt.Builder builder = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900));

        if (type != null) {
            builder.claim(JwtClaimNames.TYPE, type);
        }

        if (businessId != null) {
            builder.claim(JwtClaimNames.BUSINESS_ID, businessId);
        }

        Jwt jwt = builder.build();

        JwtAuthenticationToken authentication =
                new JwtAuthenticationToken(jwt);

        authentication.setAuthenticated(true);

        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @Test
    void employeeTokenProvidesEmployeeAndBusinessIds() {
        authenticate("25", "EMPLOYEE", 7);

        assertEquals(TokenType.EMPLOYEE, context.getRequiredTokenType());
        assertEquals(25L, context.getRequiredEmployeeId());
        assertEquals(7L, context.getRequiredBusinessId());
    }

    @Test
    void ownerTokenProvidesOwnerId() {
        authenticate("12", "OWNER", null);

        assertEquals(TokenType.OWNER, context.getRequiredTokenType());
        assertEquals(12L, context.getRequiredOwnerId());
    }

    @Test
    void ownerTokenCannotProvideEmployeeBusinessContext() {
        authenticate("12", "OWNER", null);

        assertThrows(ResponseStatusException.class,
                context::getRequiredBusinessId);
    }

    @Test
    void employeeTokenCannotBeUsedAsOwner() {
        authenticate("25", "EMPLOYEE", 7);

        assertThrows(ResponseStatusException.class,
                context::getRequiredOwnerId);
    }

    @Test
    void missingTokenTypeIsRejected() {
        authenticate("25", null, 7);

        assertThrows(ResponseStatusException.class,
                context::getRequiredTokenType);
    }

    @Test
    void invalidTokenTypeIsRejected() {
        authenticate("25", "SUPERUSER", 7);

        assertThrows(ResponseStatusException.class,
                context::getRequiredTokenType);
    }

    @Test
    void malformedSubjectIsRejected() {
        authenticate("not-a-number", "OWNER", null);

        assertThrows(ResponseStatusException.class,
                context::getRequiredOwnerId);
    }

    @Test
    void nonPositiveBusinessIdIsRejected() {
        authenticate("25", "EMPLOYEE", 0);

        assertThrows(ResponseStatusException.class,
                context::getRequiredBusinessId);
    }

    @Test
    void missingAuthenticationIsRejected() {
        SecurityContextHolder.clearContext();

        assertThrows(ResponseStatusException.class,
                context::getRequiredTokenType);
    }
}
