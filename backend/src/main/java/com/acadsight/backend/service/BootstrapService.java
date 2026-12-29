package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateAdminRequest;
import com.acadsight.backend.dto.CreateSchoolRequest;
import com.acadsight.backend.entity.RoleName;
import com.acadsight.backend.entity.School;
import com.acadsight.backend.entity.User;
import com.acadsight.backend.exception.InvalidRequestException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.SchoolRepository;
import com.acadsight.backend.repository.UserRepository;
import com.acadsight.backend.repository.UserRoleRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

/** Operator-only provisioning. No controller may call this: there is no authentication in front of it. */
@Service
@Transactional
public class BootstrapService {

    private final SchoolService schoolService;
    private final SchoolRepository schoolRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserService userService;
    private final Validator validator;

    public BootstrapService(SchoolService schoolService, SchoolRepository schoolRepository,
                            UserRepository userRepository, UserRoleRepository userRoleRepository,
                            UserService userService, Validator validator) {
        this.schoolService = schoolService;
        this.schoolRepository = schoolRepository;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.userService = userService;
        this.validator = validator;
    }

    /** Creates a school and its first administrator together; returns the school id. */
    public Long createSchool(CreateSchoolRequest school, CreateAdminRequest admin) {
        validate(school);
        validate(admin);
        Long schoolId = schoolService.createSchool(school).getId();
        createAdminUser(schoolRepository.getReferenceById(schoolId), admin);
        return schoolId;
    }

    /** For a school that has no usable administrator (e.g. created before authentication existed). */
    public void addFirstAdmin(Long schoolId, CreateAdminRequest admin) {
        validate(admin);
        School school = schoolRepository.findByIdForUpdate(schoolId)
                .orElseThrow(() -> new ResourceNotFoundException("School not found with ID: " + schoolId));
        if (userRoleRepository.countActiveAdminsExcluding(schoolId, -1L) > 0) {
            throw new InvalidRequestException(
                    "This school already has an administrator. Create more administrators by signing in.");
        }
        createAdminUser(school, admin);
    }

    /** Recovery when an administrator forgot the password; the new one is temporary. */
    public void resetAdminPassword(String email, String temporaryPassword) {
        if (temporaryPassword == null || temporaryPassword.length() < 8 || temporaryPassword.length() > 128) {
            throw new InvalidRequestException("Password must be between 8 and 128 characters.");
        }
        User user = userRepository.findByEmail(userService.normalizeEmail(email))
                .filter(u -> userRoleRepository.findRoleNames(u.getId()).contains(RoleName.ADMIN.name()))
                .orElseThrow(() -> new ResourceNotFoundException("No administrator with that email."));
        userService.setTemporaryPassword(user, temporaryPassword);
    }

    private void createAdminUser(School school, CreateAdminRequest admin) {
        userService.createUser(school, admin.getFullName(), admin.getEmail(), admin.getPhone(),
                admin.getPassword(), RoleName.ADMIN);
    }

    private <T> void validate(T request) {
        Set<ConstraintViolation<T>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new InvalidRequestException(violations.stream()
                    .map(ConstraintViolation::getMessage).sorted().collect(Collectors.joining("; ")));
        }
    }
}
