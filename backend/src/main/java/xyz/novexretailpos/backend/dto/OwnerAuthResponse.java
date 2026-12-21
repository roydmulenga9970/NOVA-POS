package xyz.novexretailpos.backend.dto;

import java.time.Instant;

public record OwnerAuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        Long ownerId,
        String name,
        String role,
        Instant issuedAt,
        Instant expiresAt
) {
}
