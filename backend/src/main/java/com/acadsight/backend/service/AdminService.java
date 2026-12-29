package com.acadsight.backend.service;

import com.acadsight.backend.dto.AccountResponse;
import com.acadsight.backend.dto.CreateAdminRequest;
import com.acadsight.backend.entity.RoleName;
import com.acadsight.backend.entity.School;
import com.acadsight.backend.entity.TeacherProfile;
import com.acadsight.backend.entity.User;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.SchoolRepository;
import com.acadsight.backend.repository.TeacherProfileRepository;
import com.acadsight.backend.repository.UserRepository;
import com.acadsight.backend.repository.UserRoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class AdminService {

    private final SchoolRepository schoolRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final TeacherProfileRepository teacherProfileRepository;
    private final UserService userService;

    public AdminService(SchoolRepository schoolRepository, UserRepository userRepository,
                        UserRoleRepository userRoleRepository, TeacherProfileRepository teacherProfileRepository,
                        UserService userService) {
        this.schoolRepository = schoolRepository;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.teacherProfileRepository = teacherProfileRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> getAdmins(Long schoolId) {
        return userRoleRepository.findAdmins(schoolId).stream().map(this::convertToResponse).toList();
    }

    public AccountResponse createAdmin(Long schoolId, CreateAdminRequest request) {
        School school = schoolRepository.findById(schoolId)
                .orElseThrow(() -> new ResourceNotFoundException("School not found with ID: " + schoolId));
        User user = userService.createUser(school, request.getFullName(), request.getEmail(),
                request.getPhone(), request.getPassword(), RoleName.ADMIN);
        return convertToResponse(user);
    }

    public AccountResponse setActive(Long schoolId, Long userId, boolean active) {
        User user = findAdmin(schoolId, userId);
        userService.setActive(user, active);
        return convertToResponse(user);
    }

    public void resetPassword(Long schoolId, Long userId, String temporaryPassword) {
        userService.setTemporaryPassword(findAdmin(schoolId, userId), temporaryPassword);
    }

    public void grantTeacherAdmin(Long schoolId, Long teacherId) {
        userService.grantAdmin(findTeacher(schoolId, teacherId).getUser());
    }

    public void revokeTeacherAdmin(Long schoolId, Long teacherId) {
        userService.revokeAdmin(findTeacher(schoolId, teacherId).getUser());
    }

    private User findAdmin(Long schoolId, Long userId) {
        return userRepository.findById(userId)
                .filter(u -> u.getSchool().getId().equals(schoolId))
                .filter(u -> userRoleRepository.findRoleNames(u.getId()).contains(RoleName.ADMIN.name()))
                .orElseThrow(() -> new ResourceNotFoundException("Administrator not found with ID: " + userId));
    }

    private TeacherProfile findTeacher(Long schoolId, Long teacherId) {
        return teacherProfileRepository.findByIdAndSchool_Id(teacherId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher profile not found with ID: " + teacherId));
    }

    private AccountResponse convertToResponse(User user) {
        return new AccountResponse(user.getId(), user.getSchool().getId(), user.getFullName(), user.getEmail(),
                user.isActive(), userRoleRepository.findRoleNames(user.getId()), user.isMustChangePassword(),
                teacherProfileRepository.findByUser_Id(user.getId()).map(TeacherProfile::getId).orElse(null), null);
    }
}
