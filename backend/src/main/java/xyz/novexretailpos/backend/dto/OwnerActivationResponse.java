package xyz.novexretailpos.backend.dto;

import java.time.Instant;

public record OwnerActivationResponse(
        Long ownerId,
        String name,
        String email,
        boolean active,
        Instant activatedAt
) {
}
