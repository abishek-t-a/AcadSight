package com.acadsight.backend.service;

import com.acadsight.backend.entity.AccountAudit;
import com.acadsight.backend.repository.AccountAuditRepository;
import com.acadsight.backend.repository.SchoolRepository;
import com.acadsight.backend.security.CurrentUser;
import com.acadsight.backend.entity.Role;
import com.acadsight.backend.entity.RoleName;
import com.acadsight.backend.entity.School;
import com.acadsight.backend.entity.User;
import com.acadsight.backend.entity.UserRole;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.InvalidRequestException;
import com.acadsight.backend.repository.RoleRepository;
import com.acadsight.backend.repository.UserRepository;
import com.acadsight.backend.repository.UserRoleRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

// The single place where accounts, roles and credentials change (no controller).
@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;

    private final SchoolRepository schoolRepository;
    private final AccountAuditRepository auditRepository;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder,
            SchoolRepository schoolRepository,
            AccountAuditRepository auditRepository) {
        this.schoolRepository = schoolRepository;
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User createUser(
            School school, String fullName, String email, String phone,
            String rawPassword, RoleName roleName) {

        String normalizedEmail = normalizeEmail(email);

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("A user with this email already exists.");
        }

        User user = new User();
        user.setSchool(school);
        user.setFullName(fullName.trim());
        user.setEmail(normalizedEmail);
        user.setPhone(normalizeOptional(phone));
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setActive(true);
        // chosen by an administrator or operator, so it must be replaced at first login
        user.setMustChangePassword(true);
        User savedUser = userRepository.save(user);

        grantRole(savedUser, roleName);
        audit(savedUser, "ACCOUNT_CREATED");

        return savedUser;
    }

    /** Every role assignment goes through here: STUDENT never combines with ADMIN or TEACHER. */
    @Transactional
    public void grantRole(User user, RoleName roleName) {
        List<String> current = userRoleRepository.findRoleNames(user.getId());
        if (current.contains(roleName.name())) {
            return;
        }
        boolean wantsStudent = roleName == RoleName.STUDENT;
        boolean conflicts = current.stream()
                .anyMatch(existing -> existing.equals(RoleName.STUDENT.name()) != wantsStudent);
        if (conflicts) {
            throw new InvalidRequestException("A student cannot also be an administrator or teacher.");
        }
        Role role = roleRepository.findByName(roleName.name())
                .orElseThrow(() -> new IllegalStateException(
                        "Role " + roleName + " is missing; run the database migrations."));

        UserRole userRole = new UserRole();
        userRole.setUser(user);
        userRole.setRole(role);
        userRoleRepository.save(userRole);
    }

    @Transactional
    public void grantAdmin(User user) {
        grantRole(user, RoleName.ADMIN);
        audit(user, "ADMIN_GRANTED");
    }

    @Transactional
    public void revokeAdmin(User user) {
        requireNotSelf(user, "You cannot remove your own administrator role.");
        userRoleRepository.findByUser_IdAndRole_Name(user.getId(), RoleName.ADMIN.name()).ifPresent(userRole -> {
            requireAnotherActiveAdmin(user);
            userRoleRepository.delete(userRole);
            user.revokeSessions();
            audit(user, "ADMIN_REVOKED");
        });
    }

    /** Deactivation revokes every session; the last active administrator is protected. */
    @Transactional
    public void setActive(User user, boolean active) {
        if (user.isActive() == active) {
            return;
        }
        if (!active) {
            requireNotSelf(user, "You cannot deactivate your own account.");
            if (userRoleRepository.findRoleNames(user.getId()).contains(RoleName.ADMIN.name())) {
                requireAnotherActiveAdmin(user);
            }
            user.revokeSessions();
        }
        user.setActive(active);
        audit(user, active ? "ACCOUNT_REACTIVATED" : "ACCOUNT_DEACTIVATED");
    }

    @Transactional
    public void setTemporaryPassword(User user, String rawPassword) {
        requireNotSelf(user, "Use the change-password operation for your own account.");
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setMustChangePassword(true);
        user.revokeSessions();
        audit(user, "PASSWORD_RESET");
    }

    @Transactional
    public void changeOwnPassword(User user, String rawPassword) {
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setMustChangePassword(false);
        user.revokeSessions();
        audit(user, "PASSWORD_CHANGED");
    }

    private void requireNotSelf(User user, String message) {
        if (user.getId().equals(CurrentUser.idOrNull())) {
            throw new InvalidRequestException(message);
        }
    }

    // The school row lock makes two admins deactivating each other run one after the other.
    private void requireAnotherActiveAdmin(User user) {
        Long schoolId = user.getSchool().getId();
        schoolRepository.findByIdForUpdate(schoolId);
        if (userRoleRepository.countActiveAdminsExcluding(schoolId, user.getId()) == 0) {
            throw new InvalidRequestException("A school must keep at least one active administrator.");
        }
    }

    private void audit(User target, String action) {
        auditRepository.save(new AccountAudit(
                target.getSchool().getId(), CurrentUser.idOrNull(), target.getId(), action));
    }

    @Transactional
    public void updateUser(User user, String fullName, String email, String phone) {

        String normalizedEmail = normalizeEmail(email);

        if (userRepository.existsByEmailAndIdNot(normalizedEmail, user.getId())) {
            throw new DuplicateResourceException("A user with this email already exists.");
        }

        // the email is the login name, so changing it is a credential change
        if (!normalizedEmail.equals(user.getEmail())) {
            user.revokeSessions();
        }
        user.setFullName(fullName.trim());
        user.setEmail(normalizedEmail);
        user.setPhone(normalizeOptional(phone));
    }

    // Trims and lowercases; the database enforces the same normal form.
    public String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new InvalidRequestException("Email must not be blank.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    // Trims; blank becomes null so optional identifiers never store "".
    public String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
