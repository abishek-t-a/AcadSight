package com.acadsight.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class CreateSchoolRequest {

    @NotBlank(message = "School name is required")
    private String name;

    @NotBlank(message = "School address is required")
    private String address;

    @Email(message = "Invalid email format")
    private String contactEmail;

    private String phone;

    public @NotBlank(message = "School name is required") String getName() {
        return name;
    }

    public void setName(@NotBlank(message = "School name is required") String name) {
        this.name = name;
    }

    public @NotBlank(message = "School address is required") String getAddress() {
        return address;
    }

    public void setAddress(@NotBlank(message = "School address is required") String address) {
        this.address = address;
    }

    public @Email(message = "Invalid email format") String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(@Email(message = "Invalid email format") String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }
}
