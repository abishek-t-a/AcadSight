package com.acadsight.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Moves students into the next academic year; all items succeed or none do. */
public class PromoteStudentsRequest {

    @NotEmpty(message = "At least one student is required")
    @Size(max = 200, message = "At most 200 students per request")
    private List<@Valid @NotNull Item> items;

    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }

    public static class Item {

        @NotNull(message = "Enrollment ID is required")
        @Positive(message = "Enrollment ID must be positive")
        private Long enrollmentId;

        @NotNull(message = "Class section ID is required")
        @Positive(message = "Class section ID must be positive")
        private Long classSectionId;

        @NotBlank(message = "Roll number is required")
        @Size(max = 30, message = "Roll number cannot exceed 30 characters")
        private String rollNumber;

        public Long getEnrollmentId() { return enrollmentId; }
        public void setEnrollmentId(Long enrollmentId) { this.enrollmentId = enrollmentId; }
        public Long getClassSectionId() { return classSectionId; }
        public void setClassSectionId(Long classSectionId) { this.classSectionId = classSectionId; }
        public String getRollNumber() { return rollNumber; }
        public void setRollNumber(String rollNumber) { this.rollNumber = rollNumber; }
    }
}
