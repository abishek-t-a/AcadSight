package com.acadsight.backend.controller;

import com.acadsight.backend.dto.TemporaryPasswordRequest;
import com.acadsight.backend.service.StudentDataViews;
import com.acadsight.backend.dto.CreateStudentRequest;
import com.acadsight.backend.dto.StudentResponse;
import com.acadsight.backend.dto.UpdateActiveStatusRequest;
import com.acadsight.backend.dto.UpdateStudentRequest;
import com.acadsight.backend.service.StudentService;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}/students")
public class StudentController {

    private final StudentService studentService;
    private final StudentDataViews views;

    public StudentController(StudentService studentService, StudentDataViews views) {
        this.views = views;
        this.studentService = studentService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StudentResponse> createStudent(
            @PathVariable Long schoolId,
            @Valid @RequestBody CreateStudentRequest request) {

        StudentResponse response = studentService.createStudent(schoolId, request);
        URI location = URI.create(
                "/api/schools/" + schoolId + "/students/" + response.getStudentProfileId()
        );
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<StudentResponse>> getStudents(
            @PathVariable Long schoolId,
            @RequestParam(required = false) Boolean active) {

        return ResponseEntity.ok(studentService.getStudents(schoolId, active));
    }

    @GetMapping("/{studentId}")
    @PreAuthorize("@access.canViewStudent(#studentId)")
    public ResponseEntity<StudentResponse> getStudentById(
            @PathVariable Long schoolId,
            @PathVariable Long studentId) {

        return ResponseEntity.ok(views.student(schoolId, studentId));
    }

    @PutMapping("/{studentId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StudentResponse> updateStudent(
            @PathVariable Long schoolId,
            @PathVariable Long studentId,
            @Valid @RequestBody UpdateStudentRequest request) {

        return ResponseEntity.ok(studentService.updateStudent(schoolId, studentId, request));
    }

    @PutMapping("/{studentId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StudentResponse> updateActiveStatus(
            @PathVariable Long schoolId,
            @PathVariable Long studentId,
            @Valid @RequestBody UpdateActiveStatusRequest request) {

        return ResponseEntity.ok(
                studentService.updateActiveStatus(schoolId, studentId, request.getActive()));
    }

    @PostMapping("/{studentId}/password")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> resetPassword(
            @PathVariable Long schoolId,
            @PathVariable Long studentId,
            @Valid @RequestBody TemporaryPasswordRequest request) {

        studentService.resetPassword(schoolId, studentId, request.getTemporaryPassword());
        return ResponseEntity.noContent().build();
    }
}
