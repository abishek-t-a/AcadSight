package com.acadsight.backend.dto;

import jakarta.validation.constraints.NotBlank;

public class CreateSchoolClassRequest {

    @NotBlank(message = "Class name is required")
    private String name;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
