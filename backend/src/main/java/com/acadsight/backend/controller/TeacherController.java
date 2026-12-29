package com.acadsight.backend.controller;

import com.acadsight.backend.dto.TemporaryPasswordRequest;
import com.acadsight.backend.dto.CreateTeacherRequest;
import com.acadsight.backend.dto.TeacherResponse;
import com.acadsight.backend.dto.UpdateActiveStatusRequest;
import com.acadsight.backend.dto.UpdateTeacherRequest;
import com.acadsight.backend.service.TeacherService;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}/teachers")
public class TeacherController {

    private final TeacherService teacherService;

    public TeacherController(TeacherService teacherService) {
        this.teacherService = teacherService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TeacherResponse> createTeacher(
            @PathVariable Long schoolId,
            @Valid @RequestBody CreateTeacherRequest request) {

        TeacherResponse response = teacherService.createTeacher(schoolId, request);
        URI location = URI.create(
                "/api/schools/" + schoolId + "/teachers/" + response.getTeacherProfileId()
        );
        return ResponseEntity.created(location).body(response);
    }

    // active: filter by active flag; unassigned=true: only teachers with no assignment on asOf (default today)
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<TeacherResponse>> getTeachers(
            @PathVariable Long schoolId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Boolean unassigned,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {

        return ResponseEntity.ok(teacherService.getTeachers(schoolId, active, unassigned, asOf));
    }

    @GetMapping("/{teacherId}")
    @PreAuthorize("@access.isAdmin() or @access.isTeacherSelf(#teacherId)")
    public ResponseEntity<TeacherResponse> getTeacherById(
            @PathVariable Long schoolId,
            @PathVariable Long teacherId) {

        return ResponseEntity.ok(teacherService.getTeacherById(schoolId, teacherId));
    }

    @PutMapping("/{teacherId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TeacherResponse> updateTeacher(
            @PathVariable Long schoolId,
            @PathVariable Long teacherId,
            @Valid @RequestBody UpdateTeacherRequest request) {

        return ResponseEntity.ok(teacherService.updateTeacher(schoolId, teacherId, request));
    }

    @PutMapping("/{teacherId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TeacherResponse> updateActiveStatus(
            @PathVariable Long schoolId,
            @PathVariable Long teacherId,
            @Valid @RequestBody UpdateActiveStatusRequest request) {

        return ResponseEntity.ok(
                teacherService.updateActiveStatus(schoolId, teacherId, request.getActive()));
    }

    @PostMapping("/{teacherId}/password")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> resetPassword(
            @PathVariable Long schoolId,
            @PathVariable Long teacherId,
            @Valid @RequestBody TemporaryPasswordRequest request) {

        teacherService.resetPassword(schoolId, teacherId, request.getTemporaryPassword());
        return ResponseEntity.noContent().build();
    }
}
