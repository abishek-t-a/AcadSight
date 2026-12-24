package com.acadsight.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateSchoolRequest {

    @NotBlank(message = "School name is required")
    @Size(max = 255, message = "School name cannot exceed 255 characters")
    private String name;

    @NotBlank(message = "School address is required")
    @Size(max = 255, message = "School address cannot exceed 255 characters")
    private String address;

    @Email(message = "Invalid email format")
    @Size(max = 255, message = "Contact email cannot exceed 255 characters")
    private String contactEmail;

    @Size(max = 255, message = "Phone cannot exceed 255 characters")
    private String phone;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
}
