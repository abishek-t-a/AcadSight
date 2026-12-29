package com.acadsight.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class TemporaryPasswordRequest {

    @NotBlank(message = "Temporary password is required")
    @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters")
    private String temporaryPassword;

    public String getTemporaryPassword() { return temporaryPassword; }
    public void setTemporaryPassword(String temporaryPassword) { this.temporaryPassword = temporaryPassword; }
}
