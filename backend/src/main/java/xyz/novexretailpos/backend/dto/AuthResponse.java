package xyz.novexretailpos.backend.dto;

import java.time.Instant;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        Long employeeId,
        String name,
        String role,
        Instant issuedAt,
        Instant expiresAt
) {
}
