package xyz.novexretailpos.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CashierLoginRequest(
        @NotBlank(message = "Cashier name is required")
        @Size(max = 100, message = "Cashier name cannot exceed 100 characters")
        String name,

        @NotBlank(message = "PIN is required")
        String pin
) {
}
