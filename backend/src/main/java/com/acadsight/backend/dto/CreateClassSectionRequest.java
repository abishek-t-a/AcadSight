package com.acadsight.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class CreateClassSectionRequest {

    @NotNull(message = "Academic year ID is required")
    @Positive(message = "Academic year ID must be positive")
    private Long academicYearId;

    @NotBlank(message = "Section name is required")
    @Size(max = 20, message = "Section name cannot exceed 20 characters")
    private String name;

    public Long getAcademicYearId() { return academicYearId; }
    public void setAcademicYearId(Long academicYearId) { this.academicYearId = academicYearId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
