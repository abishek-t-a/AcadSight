package com.acadsight.backend.controller;

import com.acadsight.backend.dto.CreateSubjectRequest;
import com.acadsight.backend.dto.SubjectResponse;
import com.acadsight.backend.service.SubjectService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}/subjects")
public class SubjectController {

    private final SubjectService subjectService;

    public SubjectController(SubjectService subjectService) {
        this.subjectService = subjectService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SubjectResponse> createSubject(
            @PathVariable Long schoolId,
            @Valid @RequestBody CreateSubjectRequest request) {

        SubjectResponse response = subjectService.createSubject(schoolId, request);

        URI location = URI.create("/api/schools/" + schoolId + "/subjects/" + response.getId());

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/{subjectId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public ResponseEntity<SubjectResponse> getSubjectById(
            @PathVariable Long schoolId,
            @PathVariable Long subjectId) {

        return ResponseEntity.ok(subjectService.getSubjectById(schoolId, subjectId));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public ResponseEntity<List<SubjectResponse>> getSubjectsBySchool(@PathVariable Long schoolId) {

        List<SubjectResponse> response = subjectService.getSubjectsBySchool(schoolId);

        return ResponseEntity.ok(response);
    }
}
