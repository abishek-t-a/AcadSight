package com.acadsight.backend.controller;

import com.acadsight.backend.dto.ClassTeacherAssignmentResponse;
import com.acadsight.backend.dto.CreateClassTeacherAssignmentRequest;
import com.acadsight.backend.service.ClassTeacherAssignmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/schools/{schoolId}/class-teacher-assignments")
public class ClassTeacherAssignmentController {

    private final ClassTeacherAssignmentService assignmentService;

    public ClassTeacherAssignmentController(ClassTeacherAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @PostMapping
    public ResponseEntity<ClassTeacherAssignmentResponse> assignClassTeacher(
            @PathVariable Long schoolId,
            @Valid @RequestBody CreateClassTeacherAssignmentRequest request) {

        ClassTeacherAssignmentResponse response =
                assignmentService.assignClassTeacher(schoolId, request);

        URI location = URI.create(
                "/api/schools/" + schoolId + "/class-teacher-assignments/" + response.getId()
        );

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/sections/{classSectionId}")
    public ResponseEntity<ClassTeacherAssignmentResponse> getClassTeacherBySection(
            @PathVariable Long schoolId,
            @PathVariable Long classSectionId) {

        ClassTeacherAssignmentResponse response =
                assignmentService.getClassTeacherBySection(schoolId, classSectionId);

        return ResponseEntity.ok(response);
    }
}
