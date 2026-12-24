package com.acadsight.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public class CreateAcademicYearRequest {

    @NotNull(message = "Start year is required")
    @Min(value = 1900, message = "Start year must be between 1900 and 2100")
    @Max(value = 2100, message = "Start year must be between 1900 and 2100")
    private Integer startYear;

    @NotNull(message = "End year is required")
    @Min(value = 1900, message = "End year must be between 1900 and 2100")
    @Max(value = 2100, message = "End year must be between 1900 and 2100")
    private Integer endYear;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    public Integer getStartYear() { return startYear; }
    public void setStartYear(Integer startYear) { this.startYear = startYear; }

    public Integer getEndYear() { return endYear; }
    public void setEndYear(Integer endYear) { this.endYear = endYear; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
}
