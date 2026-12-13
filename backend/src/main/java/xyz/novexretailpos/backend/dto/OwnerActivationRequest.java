package xyz.novexretailpos.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OwnerActivationRequest(

        @NotBlank(message = "Manager PIN is required")
        @Size(max = 72, message = "Manager PIN is too long")
        String managerPin,

        @NotBlank(message = "Email is required")
        @Email(message = "A valid email address is required")
        @Size(max = 255, message = "Email cannot exceed 255 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 12, max = 72,
                message = "Password must contain between 12 and 72 characters")
        String password
) {
    public OwnerActivationRequest {
        if (email != null) {
            email = email.trim();
        }
    }
}
