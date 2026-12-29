package com.acadsight.backend.controller;

import com.acadsight.backend.dto.SchoolResponse;
import com.acadsight.backend.dto.UpdateSchoolRequest;
import com.acadsight.backend.security.CurrentUser;
import com.acadsight.backend.service.SchoolService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Schools are created only by the command-line bootstrap; there is no HTTP endpoint for it. */
@RestController
@RequestMapping("/api/schools")
public class SchoolController {

    private final SchoolService schoolService;

    public SchoolController(SchoolService schoolService) {
        this.schoolService = schoolService;
    }

    // Only the caller's own school; the list shape is kept for existing clients.
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER', 'STUDENT')")
    public ResponseEntity<List<SchoolResponse>> getAllSchools() {
        return ResponseEntity.ok(List.of(schoolService.getSchoolById(CurrentUser.require().getSchoolId())));
    }

    @GetMapping("/{schoolId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER', 'STUDENT')")
    public ResponseEntity<SchoolResponse> getSchoolById(@PathVariable Long schoolId) {
        return ResponseEntity.ok(schoolService.getSchoolById(schoolId));
    }

    @PutMapping("/{schoolId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SchoolResponse> updateSchool(
            @PathVariable Long schoolId,
            @Valid @RequestBody UpdateSchoolRequest request) {
        return ResponseEntity.ok(schoolService.updateSchool(schoolId, request));
    }
}
