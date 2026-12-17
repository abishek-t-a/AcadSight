package com.acadsight.backend.controller;

import com.acadsight.backend.dto.CreateStudentEnrollmentRequest;
import com.acadsight.backend.dto.StudentEnrollmentResponse;
import com.acadsight.backend.service.StudentEnrollmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}")
public class StudentEnrollmentController {

    private final StudentEnrollmentService enrollmentService;

    public StudentEnrollmentController(StudentEnrollmentService enrollmentService) {
        this.enrollmentService = enrollmentService;
    }

    @PostMapping("/enrollments")
    public ResponseEntity<StudentEnrollmentResponse> createEnrollment(
            @PathVariable Long schoolId,
            @Valid @RequestBody CreateStudentEnrollmentRequest request) {

        StudentEnrollmentResponse response = enrollmentService.createEnrollment(schoolId, request);

        URI location = URI.create("/api/schools/" + schoolId + "/enrollments/" + response.getId());

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/sections/{classSectionId}/enrollments")
    public ResponseEntity<List<StudentEnrollmentResponse>> getEnrollmentsBySection(
            @PathVariable Long schoolId,
            @PathVariable Long classSectionId) {

        List<StudentEnrollmentResponse> response =
                enrollmentService.getEnrollmentsBySection(schoolId, classSectionId);

        return ResponseEntity.ok(response);
    }
}
