package xyz.novexretailpos.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CashierLoginRequest(
        @NotNull(message = "Business ID is required")
        @Positive(message = "Business ID must be positive")
        Long businessId,

        @NotBlank(message = "Cashier login name is required")
        @Size(max = 100, message = "Cashier login name cannot exceed 100 characters")
        String name,

        @NotBlank(message = "PIN is required")
        String pin
) {
}
