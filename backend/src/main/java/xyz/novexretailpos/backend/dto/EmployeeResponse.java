package xyz.novexretailpos.backend.dto;

import java.time.Instant;

public record EmployeeResponse(
        Long id,
        String name,
        String role,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
