package xyz.novexretailpos.backend.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class BusinessContext {

    public TokenType getRequiredTokenType() {
        String raw = currentJwt().getClaimAsString(JwtClaimNames.TYPE);

        if (raw == null || raw.isBlank()) {
            throw unauthorized("Token type claim is missing");
        }

        try {
            return TokenType.valueOf(raw);
        } catch (IllegalArgumentException exception) {
            throw unauthorized("Token type claim is invalid");
        }
    }

    public Long getRequiredOwnerId() {
        requireTokenType(TokenType.OWNER);
        return getRequiredSubjectId();
    }

    public Long getRequiredEmployeeId() {
        requireTokenType(TokenType.EMPLOYEE);
        return getRequiredSubjectId();
    }

    public Long getRequiredBusinessId() {
        requireTokenType(TokenType.EMPLOYEE);

        Object claim = currentJwt().getClaim(JwtClaimNames.BUSINESS_ID);

        if (!(claim instanceof Number number)) {
            throw unauthorized("Employee token has no valid business context");
        }

        long businessId = number.longValue();

        if (businessId <= 0 || number.doubleValue() != businessId) {
            throw unauthorized("Employee token has an invalid business ID");
        }

        return businessId;
    }

    private void requireTokenType(TokenType expected) {
        if (getRequiredTokenType() != expected) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This operation requires a " + expected + " token"
            );
        }
    }

    private Long getRequiredSubjectId() {
        String subject = currentJwt().getSubject();

        try {
            long id = Long.parseLong(subject);

            if (id <= 0) {
                throw unauthorized("Token subject must be a positive ID");
            }

            return id;
        } catch (NumberFormatException exception) {
            throw unauthorized("Token subject is invalid");
        }
    }

    private Jwt currentJwt() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw unauthorized("Valid JWT authentication is required");
        }

        return jwt;
    }

    private ResponseStatusException unauthorized(String message) {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, message);
    }
}
