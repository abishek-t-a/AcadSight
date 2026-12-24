package com.acadsight.backend.controller;

import com.acadsight.backend.dto.CreateStudentRequest;
import com.acadsight.backend.dto.StudentResponse;
import com.acadsight.backend.dto.UpdateActiveStatusRequest;
import com.acadsight.backend.dto.UpdateStudentRequest;
import com.acadsight.backend.service.StudentService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}/students")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @PostMapping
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
    public ResponseEntity<List<StudentResponse>> getStudents(
            @PathVariable Long schoolId,
            @RequestParam(required = false) Boolean active) {

        return ResponseEntity.ok(studentService.getStudents(schoolId, active));
    }

    @GetMapping("/{studentId}")
    public ResponseEntity<StudentResponse> getStudentById(
            @PathVariable Long schoolId,
            @PathVariable Long studentId) {

        return ResponseEntity.ok(studentService.getStudentById(schoolId, studentId));
    }

    @PutMapping("/{studentId}")
    public ResponseEntity<StudentResponse> updateStudent(
            @PathVariable Long schoolId,
            @PathVariable Long studentId,
            @Valid @RequestBody UpdateStudentRequest request) {

        return ResponseEntity.ok(studentService.updateStudent(schoolId, studentId, request));
    }

    @PutMapping("/{studentId}/status")
    public ResponseEntity<StudentResponse> updateActiveStatus(
            @PathVariable Long schoolId,
            @PathVariable Long studentId,
            @Valid @RequestBody UpdateActiveStatusRequest request) {

        return ResponseEntity.ok(
                studentService.updateActiveStatus(schoolId, studentId, request.getActive()));
    }
}
