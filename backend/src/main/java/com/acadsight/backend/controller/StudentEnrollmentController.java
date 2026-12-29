package com.acadsight.backend.controller;

import com.acadsight.backend.dto.PromoteStudentsRequest;
import com.acadsight.backend.dto.SectionTransferResponse;
import com.acadsight.backend.service.PromotionService;
import com.acadsight.backend.service.StudentDataViews;
import com.acadsight.backend.dto.CreateStudentEnrollmentRequest;
import com.acadsight.backend.dto.StudentEnrollmentResponse;
import com.acadsight.backend.dto.TransferEnrollmentRequest;
import com.acadsight.backend.dto.UpdateEnrollmentStatusRequest;
import com.acadsight.backend.entity.EnrollmentStatus;
import com.acadsight.backend.service.StudentEnrollmentService;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}")
public class StudentEnrollmentController {

    private final StudentEnrollmentService enrollmentService;
    private final StudentDataViews views;
    private final PromotionService promotionService;

    public StudentEnrollmentController(StudentEnrollmentService enrollmentService, StudentDataViews views,
                                       PromotionService promotionService) {
        this.promotionService = promotionService;
        this.views = views;
        this.enrollmentService = enrollmentService;
    }

    @PostMapping("/enrollments")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StudentEnrollmentResponse> createEnrollment(
            @PathVariable Long schoolId,
            @Valid @RequestBody CreateStudentEnrollmentRequest request) {

        StudentEnrollmentResponse response = enrollmentService.createEnrollment(schoolId, request);

        URI location = URI.create("/api/schools/" + schoolId + "/enrollments/" + response.getId());

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/enrollments/{enrollmentId}")
    @PreAuthorize("@access.canViewEnrollment(#enrollmentId)")
    public ResponseEntity<StudentEnrollmentResponse> getEnrollmentById(
            @PathVariable Long schoolId,
            @PathVariable Long enrollmentId) {

        return ResponseEntity.ok(enrollmentService.getEnrollmentById(schoolId, enrollmentId));
    }

    // ROSTER; optional ?status=ACTIVE|COMPLETED|WITHDRAWN
    @GetMapping("/sections/{classSectionId}/enrollments")
    @PreAuthorize("@access.canViewRoster(#classSectionId)")
    public ResponseEntity<List<StudentEnrollmentResponse>> getEnrollmentsBySection(
            @PathVariable Long schoolId,
            @PathVariable Long classSectionId,
            @RequestParam(required = false) EnrollmentStatus status) {

        return ResponseEntity.ok(
                views.roster(schoolId, classSectionId, status));
    }

    // STUDENT ENROLLMENT HISTORY
    @GetMapping("/students/{studentId}/enrollments")
    @PreAuthorize("@access.canViewStudent(#studentId)")
    public ResponseEntity<List<StudentEnrollmentResponse>> getEnrollmentsByStudent(
            @PathVariable Long schoolId,
            @PathVariable Long studentId) {

        return ResponseEntity.ok(views.history(schoolId, studentId));
    }

    // SAME-YEAR SECTION TRANSFER
    @PutMapping("/enrollments/{enrollmentId}/section")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StudentEnrollmentResponse> transferSection(
            @PathVariable Long schoolId,
            @PathVariable Long enrollmentId,
            @Valid @RequestBody TransferEnrollmentRequest request) {

        return ResponseEntity.ok(enrollmentService.transferSection(schoolId, enrollmentId, request));
    }

    // STATUS UPDATE (withdraw / complete / reinstate)
    @PutMapping("/enrollments/{enrollmentId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StudentEnrollmentResponse> updateStatus(
            @PathVariable Long schoolId,
            @PathVariable Long enrollmentId,
            @Valid @RequestBody UpdateEnrollmentStatusRequest request) {

        return ResponseEntity.ok(enrollmentService.updateStatus(schoolId, enrollmentId, request));
    }

    // SECTION TRANSFER HISTORY
    @GetMapping("/enrollments/{enrollmentId}/transfers")
    @PreAuthorize("@access.canViewEnrollment(#enrollmentId)")
    public ResponseEntity<List<SectionTransferResponse>> getTransfers(
            @PathVariable Long schoolId,
            @PathVariable Long enrollmentId) {

        return ResponseEntity.ok(enrollmentService.getTransfers(schoolId, enrollmentId));
    }

    // PROMOTE / REPEAT: new enrollments in the next academic year, all or nothing
    @PostMapping("/promotions")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<StudentEnrollmentResponse>> promote(
            @PathVariable Long schoolId,
            @Valid @RequestBody PromoteStudentsRequest request) {

        return ResponseEntity.ok(promotionService.promote(schoolId, request));
    }
}
