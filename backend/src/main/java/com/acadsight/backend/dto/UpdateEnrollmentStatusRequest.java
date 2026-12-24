package com.acadsight.backend.dto;

import com.acadsight.backend.entity.EnrollmentStatus;
import jakarta.validation.constraints.NotNull;

public class UpdateEnrollmentStatusRequest {

    @NotNull(message = "Status is required")
    private EnrollmentStatus status;

    public EnrollmentStatus getStatus() { return status; }
    public void setStatus(EnrollmentStatus status) { this.status = status; }
}
