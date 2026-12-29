package com.acadsight.backend.controller;

import com.acadsight.backend.dto.CorrectAssignmentRequest;
import com.acadsight.backend.dto.CreateTeacherAssignmentRequest;
import com.acadsight.backend.dto.EndAssignmentRequest;
import com.acadsight.backend.dto.ReassignAssignmentRequest;
import com.acadsight.backend.dto.TeacherAssignmentResponse;
import com.acadsight.backend.service.TeacherAssignmentService;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}")
public class TeacherAssignmentController {

    private final TeacherAssignmentService assignmentService;

    public TeacherAssignmentController(TeacherAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    // ASSIGN
    @PostMapping("/teacher-assignments")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TeacherAssignmentResponse> createAssignment(
            @PathVariable Long schoolId,
            @Valid @RequestBody CreateTeacherAssignmentRequest request) {

        TeacherAssignmentResponse response = assignmentService.createAssignment(schoolId, request);
        return ResponseEntity.created(location(schoolId, response.getId())).body(response);
    }

    // REASSIGN (keeps the old row as history)
    @PostMapping("/teacher-assignments/{assignmentId}/reassign")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TeacherAssignmentResponse> reassign(
            @PathVariable Long schoolId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody ReassignAssignmentRequest request) {

        TeacherAssignmentResponse response = assignmentService.reassign(schoolId, assignmentId, request);
        return ResponseEntity.created(location(schoolId, response.getId())).body(response);
    }

    // END
    @PostMapping("/teacher-assignments/{assignmentId}/end")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TeacherAssignmentResponse> endAssignment(
            @PathVariable Long schoolId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody EndAssignmentRequest request) {

        return ResponseEntity.ok(assignmentService.endAssignment(schoolId, assignmentId, request));
    }

    // CORRECT
    @PutMapping("/teacher-assignments/{assignmentId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TeacherAssignmentResponse> correctAssignment(
            @PathVariable Long schoolId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody CorrectAssignmentRequest request) {

        return ResponseEntity.ok(assignmentService.correctAssignment(schoolId, assignmentId, request));
    }

    // GET BY ID
    @GetMapping("/teacher-assignments/{assignmentId}")
    @PreAuthorize("@access.canViewSubjectAssignment(#assignmentId)")
    public ResponseEntity<TeacherAssignmentResponse> getAssignmentById(
            @PathVariable Long schoolId,
            @PathVariable Long assignmentId) {

        return ResponseEntity.ok(assignmentService.getAssignmentById(schoolId, assignmentId));
    }

    // CURRENT (or as-of) ASSIGNMENTS OF A SECTION
    @GetMapping("/sections/{classSectionId}/teacher-assignments")
    @PreAuthorize("@access.canViewRoster(#classSectionId)")
    public ResponseEntity<List<TeacherAssignmentResponse>> getBySection(
            @PathVariable Long schoolId,
            @PathVariable Long classSectionId,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {

        return ResponseEntity.ok(assignmentService.getBySection(schoolId, classSectionId, subjectId, asOf));
    }

    // FULL HISTORY OF A SECTION
    @GetMapping("/sections/{classSectionId}/teacher-assignments/history")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<TeacherAssignmentResponse>> getHistoryBySection(
            @PathVariable Long schoolId,
            @PathVariable Long classSectionId,
            @RequestParam(required = false) Long subjectId) {

        return ResponseEntity.ok(assignmentService.getHistoryBySection(schoolId, classSectionId, subjectId));
    }

    // ASSIGNMENTS OF A TEACHER (history unless asOf is given)
    @GetMapping("/teachers/{teacherId}/teacher-assignments")
    @PreAuthorize("@access.isAdmin() or @access.isTeacherSelf(#teacherId)")
    public ResponseEntity<List<TeacherAssignmentResponse>> getByTeacher(
            @PathVariable Long schoolId,
            @PathVariable Long teacherId,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Long classSectionId,
            @RequestParam(required = false) Long academicYearId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {

        return ResponseEntity.ok(assignmentService.getByTeacher(
                schoolId, teacherId, subjectId, classSectionId, academicYearId, asOf));
    }

    private URI location(Long schoolId, Long id) {
        return URI.create("/api/schools/" + schoolId + "/teacher-assignments/" + id);
    }
}
