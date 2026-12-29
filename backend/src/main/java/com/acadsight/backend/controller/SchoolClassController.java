package com.acadsight.backend.controller;

import com.acadsight.backend.dto.CreateSchoolClassRequest;
import com.acadsight.backend.dto.SchoolClassResponse;
import com.acadsight.backend.service.SchoolClassService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}/classes")
public class SchoolClassController {

    private final SchoolClassService schoolClassService;

    public SchoolClassController(SchoolClassService schoolClassService) {
        this.schoolClassService = schoolClassService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SchoolClassResponse> createSchoolClass(
            @PathVariable Long schoolId,
            @Valid @RequestBody CreateSchoolClassRequest request) {

        SchoolClassResponse response =
                schoolClassService.createSchoolClass(schoolId, request);

        URI location = URI.create(
                "/api/schools/" + schoolId + "/classes/" + response.getId()
        );

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public ResponseEntity<List<SchoolClassResponse>> getClassesBySchool(
            @PathVariable Long schoolId) {

        List<SchoolClassResponse> response =
                schoolClassService.getClassesBySchool(schoolId);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{classId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public ResponseEntity<SchoolClassResponse> getSchoolClassById(
            @PathVariable Long schoolId,
            @PathVariable Long classId) {

        SchoolClassResponse response =
                schoolClassService.getSchoolClassById(schoolId, classId);

        return ResponseEntity.ok(response);
    }
}
