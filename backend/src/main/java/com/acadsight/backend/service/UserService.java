package com.acadsight.backend.service;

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

import java.util.Locale;

// Internal helper shared by TeacherService and StudentService (no controller).
@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder) {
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

        Role role = roleRepository.findByName(roleName.name())
                .orElseThrow(() -> new IllegalStateException(
                        "Role " + roleName + " is missing; run the database migrations."
                ));

        User user = new User();
        user.setSchool(school);
        user.setFullName(fullName.trim());
        user.setEmail(normalizedEmail);
        user.setPhone(normalizeOptional(phone));
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setActive(true);
        User savedUser = userRepository.save(user);

        UserRole userRole = new UserRole();
        userRole.setUser(savedUser);
        userRole.setRole(role);
        userRoleRepository.save(userRole);

        return savedUser;
    }

    @Transactional
    public void updateUser(User user, String fullName, String email, String phone) {

        String normalizedEmail = normalizeEmail(email);

        if (userRepository.existsByEmailAndIdNot(normalizedEmail, user.getId())) {
            throw new DuplicateResourceException("A user with this email already exists.");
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
