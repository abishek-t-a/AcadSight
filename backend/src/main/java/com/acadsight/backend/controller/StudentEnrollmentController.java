package com.acadsight.backend.controller;

import com.acadsight.backend.dto.CreateStudentEnrollmentRequest;
import com.acadsight.backend.dto.StudentEnrollmentResponse;
import com.acadsight.backend.dto.TransferEnrollmentRequest;
import com.acadsight.backend.dto.UpdateEnrollmentStatusRequest;
import com.acadsight.backend.entity.EnrollmentStatus;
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

    @GetMapping("/enrollments/{enrollmentId}")
    public ResponseEntity<StudentEnrollmentResponse> getEnrollmentById(
            @PathVariable Long schoolId,
            @PathVariable Long enrollmentId) {

        return ResponseEntity.ok(enrollmentService.getEnrollmentById(schoolId, enrollmentId));
    }

    // ROSTER; optional ?status=ACTIVE|COMPLETED|WITHDRAWN
    @GetMapping("/sections/{classSectionId}/enrollments")
    public ResponseEntity<List<StudentEnrollmentResponse>> getEnrollmentsBySection(
            @PathVariable Long schoolId,
            @PathVariable Long classSectionId,
            @RequestParam(required = false) EnrollmentStatus status) {

        return ResponseEntity.ok(
                enrollmentService.getEnrollmentsBySection(schoolId, classSectionId, status));
    }

    // STUDENT ENROLLMENT HISTORY
    @GetMapping("/students/{studentId}/enrollments")
    public ResponseEntity<List<StudentEnrollmentResponse>> getEnrollmentsByStudent(
            @PathVariable Long schoolId,
            @PathVariable Long studentId) {

        return ResponseEntity.ok(enrollmentService.getEnrollmentsByStudent(schoolId, studentId));
    }

    // SAME-YEAR SECTION TRANSFER
    @PutMapping("/enrollments/{enrollmentId}/section")
    public ResponseEntity<StudentEnrollmentResponse> transferSection(
            @PathVariable Long schoolId,
            @PathVariable Long enrollmentId,
            @Valid @RequestBody TransferEnrollmentRequest request) {

        return ResponseEntity.ok(enrollmentService.transferSection(schoolId, enrollmentId, request));
    }

    // STATUS UPDATE (withdraw / complete / reinstate)
    @PutMapping("/enrollments/{enrollmentId}/status")
    public ResponseEntity<StudentEnrollmentResponse> updateStatus(
            @PathVariable Long schoolId,
            @PathVariable Long enrollmentId,
            @Valid @RequestBody UpdateEnrollmentStatusRequest request) {

        return ResponseEntity.ok(enrollmentService.updateStatus(schoolId, enrollmentId, request));
    }
}
