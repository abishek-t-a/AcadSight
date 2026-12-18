package com.acadsight.backend.controller;

import com.acadsight.backend.dto.CreateTeacherAssignmentRequest;
import com.acadsight.backend.dto.TeacherAssignmentResponse;
import com.acadsight.backend.service.TeacherAssignmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}")
public class TeacherAssignmentController {

    private final TeacherAssignmentService assignmentService;

    public TeacherAssignmentController(TeacherAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @PostMapping("/teacher-assignments")
    public ResponseEntity<TeacherAssignmentResponse> createAssignment(
            @PathVariable Long schoolId,
            @Valid @RequestBody CreateTeacherAssignmentRequest request) {

        TeacherAssignmentResponse response = assignmentService.createAssignment(schoolId, request);

        URI location = URI.create(
                "/api/schools/" + schoolId + "/teacher-assignments/" + response.getId()
        );

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/sections/{classSectionId}/teacher-assignments")
    public ResponseEntity<List<TeacherAssignmentResponse>> getAssignmentsBySection(
            @PathVariable Long schoolId,
            @PathVariable Long classSectionId) {

        List<TeacherAssignmentResponse> response =
                assignmentService.getAssignmentsBySection(schoolId, classSectionId);

        return ResponseEntity.ok(response);
    }
}
