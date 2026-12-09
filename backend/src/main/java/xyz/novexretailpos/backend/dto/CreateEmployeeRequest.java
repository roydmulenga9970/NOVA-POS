package xyz.novexretailpos.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateEmployeeRequest(
        @NotBlank(message = "Employee name is required")
        @Size(max = 100, message = "Name cannot exceed 100 characters")
        String name,

        @NotBlank(message = "PIN is required")
        @Size(max = 72, message = "PIN cannot exceed 72 characters")
        String pin
) {
}
