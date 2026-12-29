package com.acadsight.backend.service;

import com.acadsight.backend.dto.AccountResponse;
import com.acadsight.backend.dto.ChangePasswordRequest;
import com.acadsight.backend.entity.User;
import com.acadsight.backend.exception.InvalidRequestException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.UserRepository;
import com.acadsight.backend.security.AcadSightPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserService userService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, UserService userService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public AccountResponse describe(AcadSightPrincipal principal) {
        User user = findUser(principal.getUserId());
        return new AccountResponse(
                user.getId(), principal.getSchoolId(), user.getFullName(), user.getEmail(), user.isActive(),
                principal.getRoles().stream().map(Enum::name).toList(), user.isMustChangePassword(),
                principal.getTeacherProfileId(), principal.getStudentProfileId());
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = findUser(userId);
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new InvalidRequestException("The current password is incorrect.");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new InvalidRequestException("The new password must differ from the current one.");
        }
        userService.changeOwnPassword(user, request.getNewPassword());
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
