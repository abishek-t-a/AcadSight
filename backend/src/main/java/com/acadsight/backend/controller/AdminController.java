package com.acadsight.backend.controller;

import com.acadsight.backend.dto.AccountResponse;
import com.acadsight.backend.dto.CreateAdminRequest;
import com.acadsight.backend.dto.TemporaryPasswordRequest;
import com.acadsight.backend.dto.UpdateActiveStatusRequest;
import com.acadsight.backend.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/admins")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AccountResponse> getAdmins(@PathVariable Long schoolId) {
        return adminService.getAdmins(schoolId);
    }

    @PostMapping("/admins")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AccountResponse> createAdmin(
            @PathVariable Long schoolId, @Valid @RequestBody CreateAdminRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createAdmin(schoolId, request));
    }

    @PutMapping("/admins/{userId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public AccountResponse updateStatus(@PathVariable Long schoolId, @PathVariable Long userId,
                                        @Valid @RequestBody UpdateActiveStatusRequest request) {
        return adminService.setActive(schoolId, userId, request.getActive());
    }

    @PostMapping("/admins/{userId}/password")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> resetPassword(@PathVariable Long schoolId, @PathVariable Long userId,
                                              @Valid @RequestBody TemporaryPasswordRequest request) {
        adminService.resetPassword(schoolId, userId, request.getTemporaryPassword());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/teachers/{teacherId}/admin-role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> grantAdmin(@PathVariable Long schoolId, @PathVariable Long teacherId) {
        adminService.grantTeacherAdmin(schoolId, teacherId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/teachers/{teacherId}/admin-role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> revokeAdmin(@PathVariable Long schoolId, @PathVariable Long teacherId) {
        adminService.revokeTeacherAdmin(schoolId, teacherId);
        return ResponseEntity.noContent().build();
    }
}
