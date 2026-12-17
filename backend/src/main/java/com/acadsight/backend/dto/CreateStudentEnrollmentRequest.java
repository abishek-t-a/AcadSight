package com.acadsight.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class CreateStudentEnrollmentRequest {

    @NotNull(message = "Student profile ID is required")
    @Positive(message = "Student profile ID must be positive")
    private Long studentProfileId;

    @NotNull(message = "Class section ID is required")
    @Positive(message = "Class section ID must be positive")
    private Long classSectionId;

    @NotNull(message = "Academic year ID is required")
    @Positive(message = "Academic year ID must be positive")
    private Long academicYearId;

    @NotBlank(message = "Roll number is required")
    @Size(max = 30, message = "Roll number cannot exceed 30 characters")
    private String rollNumber;

    public Long getStudentProfileId() { return studentProfileId; }
    public void setStudentProfileId(Long studentProfileId) { this.studentProfileId = studentProfileId; }

    public Long getClassSectionId() { return classSectionId; }
    public void setClassSectionId(Long classSectionId) { this.classSectionId = classSectionId; }

    public Long getAcademicYearId() { return academicYearId; }
    public void setAcademicYearId(Long academicYearId) { this.academicYearId = academicYearId; }

    public String getRollNumber() { return rollNumber; }
    public void setRollNumber(String rollNumber) { this.rollNumber = rollNumber; }
}
