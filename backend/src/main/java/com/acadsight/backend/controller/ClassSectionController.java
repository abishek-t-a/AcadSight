package com.acadsight.backend.controller;

import com.acadsight.backend.dto.CreateClassSectionRequest;
import com.acadsight.backend.dto.ClassSectionResponse;
import com.acadsight.backend.service.ClassSectionService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}/classes/{classId}/sections")
public class ClassSectionController {

    private final ClassSectionService classSectionService;

    public ClassSectionController(ClassSectionService classSectionService) {
        this.classSectionService = classSectionService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ClassSectionResponse> createClassSection(
            @PathVariable Long schoolId,
            @PathVariable Long classId,
            @Valid @RequestBody CreateClassSectionRequest request) {

        ClassSectionResponse response =
                classSectionService.createClassSection(schoolId, classId, request);

        URI location = URI.create(
                "/api/schools/" + schoolId + "/classes/" + classId
                        + "/sections/" + response.getId()
        );

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/{sectionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public ResponseEntity<ClassSectionResponse> getSectionById(
            @PathVariable Long schoolId,
            @PathVariable Long classId,
            @PathVariable Long sectionId) {

        return ResponseEntity.ok(classSectionService.getSectionById(schoolId, classId, sectionId));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public ResponseEntity<List<ClassSectionResponse>> getSectionsByClass(
            @PathVariable Long schoolId,
            @PathVariable Long classId,
            @RequestParam Long academicYearId) {

        List<ClassSectionResponse> response =
                classSectionService.getSectionsByClass(schoolId, classId, academicYearId);

        return ResponseEntity.ok(response);
    }
}
