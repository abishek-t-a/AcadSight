package com.acadsight.backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record SectionTransferResponse(
        Long id,
        Long academicYearId,
        Long fromSectionId,
        String fromSectionName,
        Long toSectionId,
        String toSectionName,
        String fromRollNumber,
        String toRollNumber,
        LocalDate effectiveDate,
        Long transferredByUserId,
        LocalDateTime recordedAt) {
}
