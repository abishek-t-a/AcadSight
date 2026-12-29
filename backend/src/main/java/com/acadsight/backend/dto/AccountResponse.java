package com.acadsight.backend.dto;

import java.util.List;

/** Safe identity of an account; never carries credentials. */
public record AccountResponse(
        Long userId,
        Long schoolId,
        String fullName,
        String email,
        boolean active,
        List<String> roles,
        boolean mustChangePassword,
        Long teacherProfileId,
        Long studentProfileId) {
}
