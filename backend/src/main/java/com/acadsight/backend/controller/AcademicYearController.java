package com.acadsight.backend.controller;

import com.acadsight.backend.dto.AcademicYearResponse;
import com.acadsight.backend.dto.CreateAcademicYearRequest;
import com.acadsight.backend.service.AcademicYearService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}/academic-years")
public class AcademicYearController {

    private final AcademicYearService academicYearService;

    public AcademicYearController(AcademicYearService academicYearService) {
        this.academicYearService = academicYearService;
    }

    // CREATE ACADEMIC YEAR
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AcademicYearResponse> createAcademicYear(
            @PathVariable Long schoolId,
            @Valid @RequestBody CreateAcademicYearRequest request) {

        AcademicYearResponse response =
                academicYearService.createAcademicYear(schoolId, request);

        URI location = URI.create(
                "/api/schools/" + schoolId
                        + "/academic-years/" + response.getId()
        );

        return ResponseEntity.created(location).body(response);
    }

    // GET ALL ACADEMIC YEARS
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public ResponseEntity<List<AcademicYearResponse>> getAcademicYears(
            @PathVariable Long schoolId) {

        List<AcademicYearResponse> academicYears =
                academicYearService.getAcademicYearsBySchool(schoolId);

        return ResponseEntity.ok(academicYears);
    }

    // GET CURRENT ACADEMIC YEAR
    @GetMapping("/current")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public ResponseEntity<AcademicYearResponse> getCurrentAcademicYear(
            @PathVariable Long schoolId) {

        AcademicYearResponse response =
                academicYearService.getCurrentAcademicYear(schoolId);

        return ResponseEntity.ok(response);
    }

    // GET ACADEMIC YEAR BY ID
    @GetMapping("/{academicYearId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public ResponseEntity<AcademicYearResponse> getAcademicYearById(
            @PathVariable Long schoolId,
            @PathVariable Long academicYearId) {

        return ResponseEntity.ok(academicYearService.getAcademicYearById(schoolId, academicYearId));
    }

    // ACTIVATE AN ACADEMIC YEAR
    @PutMapping("/{academicYearId}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AcademicYearResponse> setCurrentAcademicYear(
            @PathVariable Long schoolId,
            @PathVariable Long academicYearId) {

        AcademicYearResponse response =
                academicYearService.setCurrentAcademicYear(
                        schoolId, academicYearId
                );

        return ResponseEntity.ok(response);
    }
}
