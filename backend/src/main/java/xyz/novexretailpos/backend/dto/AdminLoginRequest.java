package xyz.novexretailpos.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AdminLoginRequest(
        @NotNull(message = "Business ID is required")
        @Positive(message = "Business ID must be positive")
        Long businessId,

        @NotBlank(message = "PIN is required")
        String pin
) {
}
