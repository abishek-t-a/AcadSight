package com.acadsight.backend.controller;

import com.acadsight.backend.dto.ClassTeacherAssignmentResponse;
import com.acadsight.backend.dto.CorrectAssignmentRequest;
import com.acadsight.backend.dto.CreateClassTeacherAssignmentRequest;
import com.acadsight.backend.dto.EndAssignmentRequest;
import com.acadsight.backend.dto.ReassignAssignmentRequest;
import com.acadsight.backend.service.ClassTeacherAssignmentService;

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
public class ClassTeacherAssignmentController {

    private final ClassTeacherAssignmentService assignmentService;

    public ClassTeacherAssignmentController(ClassTeacherAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    // ASSIGN
    @PostMapping("/class-teacher-assignments")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ClassTeacherAssignmentResponse> createAssignment(
            @PathVariable Long schoolId,
            @Valid @RequestBody CreateClassTeacherAssignmentRequest request) {

        ClassTeacherAssignmentResponse response = assignmentService.createAssignment(schoolId, request);
        return ResponseEntity.created(location(schoolId, response.getId())).body(response);
    }

    // REASSIGN (keeps the old row as history)
    @PostMapping("/class-teacher-assignments/{assignmentId}/reassign")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ClassTeacherAssignmentResponse> reassign(
            @PathVariable Long schoolId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody ReassignAssignmentRequest request) {

        ClassTeacherAssignmentResponse response = assignmentService.reassign(schoolId, assignmentId, request);
        return ResponseEntity.created(location(schoolId, response.getId())).body(response);
    }

    // END
    @PostMapping("/class-teacher-assignments/{assignmentId}/end")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ClassTeacherAssignmentResponse> endAssignment(
            @PathVariable Long schoolId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody EndAssignmentRequest request) {

        return ResponseEntity.ok(assignmentService.endAssignment(schoolId, assignmentId, request));
    }

    // CORRECT
    @PutMapping("/class-teacher-assignments/{assignmentId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ClassTeacherAssignmentResponse> correctAssignment(
            @PathVariable Long schoolId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody CorrectAssignmentRequest request) {

        return ResponseEntity.ok(assignmentService.correctAssignment(schoolId, assignmentId, request));
    }

    // GET BY ID
    @GetMapping("/class-teacher-assignments/{assignmentId}")
    @PreAuthorize("@access.canViewClassAssignment(#assignmentId)")
    public ResponseEntity<ClassTeacherAssignmentResponse> getAssignmentById(
            @PathVariable Long schoolId,
            @PathVariable Long assignmentId) {

        return ResponseEntity.ok(assignmentService.getAssignmentById(schoolId, assignmentId));
    }

    // CURRENT (or as-of) ASSIGNMENTS OF A SECTION
    @GetMapping("/sections/{classSectionId}/class-teacher-assignments")
    @PreAuthorize("@access.canViewRoster(#classSectionId)")
    public ResponseEntity<List<ClassTeacherAssignmentResponse>> getBySection(
            @PathVariable Long schoolId,
            @PathVariable Long classSectionId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {

        return ResponseEntity.ok(assignmentService.getBySection(schoolId, classSectionId, asOf));
    }

    // FULL HISTORY OF A SECTION
    @GetMapping("/sections/{classSectionId}/class-teacher-assignments/history")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ClassTeacherAssignmentResponse>> getHistoryBySection(
            @PathVariable Long schoolId,
            @PathVariable Long classSectionId) {

        return ResponseEntity.ok(assignmentService.getHistoryBySection(schoolId, classSectionId));
    }

    // ASSIGNMENTS OF A TEACHER (history unless asOf is given)
    @GetMapping("/teachers/{teacherId}/class-teacher-assignments")
    @PreAuthorize("@access.isAdmin() or @access.isTeacherSelf(#teacherId)")
    public ResponseEntity<List<ClassTeacherAssignmentResponse>> getByTeacher(
            @PathVariable Long schoolId,
            @PathVariable Long teacherId,
            @RequestParam(required = false) Long classSectionId,
            @RequestParam(required = false) Long academicYearId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {

        return ResponseEntity.ok(assignmentService.getByTeacher(
                schoolId, teacherId, classSectionId, academicYearId, asOf));
    }

    private URI location(Long schoolId, Long id) {
        return URI.create("/api/schools/" + schoolId + "/class-teacher-assignments/" + id);
    }
}
