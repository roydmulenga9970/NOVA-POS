package xyz.novexretailpos.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record AdminLoginRequest(
        @NotBlank(message = "PIN is required")
        String pin
) {
}
