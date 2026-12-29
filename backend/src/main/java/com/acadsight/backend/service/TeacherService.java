package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateTeacherRequest;
import com.acadsight.backend.dto.TeacherResponse;
import com.acadsight.backend.dto.UpdateTeacherRequest;
import com.acadsight.backend.entity.RoleName;
import com.acadsight.backend.entity.School;
import com.acadsight.backend.entity.TeacherProfile;
import com.acadsight.backend.entity.User;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.ClassTeacherAssignmentRepository;
import com.acadsight.backend.repository.SchoolRepository;
import com.acadsight.backend.repository.TeacherAssignmentRepository;
import com.acadsight.backend.repository.TeacherProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class TeacherService {

    private final TeacherProfileRepository teacherProfileRepository;
    private final SchoolRepository schoolRepository;
    private final TeacherAssignmentRepository teacherAssignmentRepository;
    private final ClassTeacherAssignmentRepository classTeacherAssignmentRepository;
    private final UserService userService;
    private final Clock clock;

    public TeacherService(
            TeacherProfileRepository teacherProfileRepository,
            SchoolRepository schoolRepository,
            TeacherAssignmentRepository teacherAssignmentRepository,
            ClassTeacherAssignmentRepository classTeacherAssignmentRepository,
            UserService userService,
            Clock clock) {
        this.teacherProfileRepository = teacherProfileRepository;
        this.schoolRepository = schoolRepository;
        this.teacherAssignmentRepository = teacherAssignmentRepository;
        this.classTeacherAssignmentRepository = classTeacherAssignmentRepository;
        this.userService = userService;
        this.clock = clock;
    }

    // CREATE TEACHER (user + TEACHER role + profile)
    @Transactional
    public TeacherResponse createTeacher(Long schoolId, CreateTeacherRequest request) {

        School school = findSchool(schoolId);
        String employeeNumber = userService.normalizeOptional(request.getEmployeeNumber());

        if (employeeNumber != null
                && teacherProfileRepository.existsBySchool_IdAndEmployeeNumber(schoolId, employeeNumber)) {
            throw new DuplicateResourceException(
                    "Employee number " + employeeNumber + " already exists in this school."
            );
        }

        User user = userService.createUser(
                school, request.getFullName(), request.getEmail(), request.getPhone(),
                request.getPassword(), RoleName.TEACHER
        );

        TeacherProfile teacher = new TeacherProfile();
        teacher.setUser(user);
        teacher.setSchool(school);
        teacher.setEmployeeNumber(employeeNumber);

        return convertToResponse(teacherProfileRepository.save(teacher));
    }

    // GET TEACHER BY ID
    @Transactional(readOnly = true)
    public TeacherResponse getTeacherById(Long schoolId, Long teacherId) {
        return convertToResponse(findTeacher(schoolId, teacherId));
    }

    // LIST TEACHERS
    // active: null = all, true/false = filter by user active flag.
    // unassigned: true = only teachers with no subject or class-teacher
    // assignment in effect on asOf (default today).
    @Transactional(readOnly = true)
    public List<TeacherResponse> getTeachers(
            Long schoolId, Boolean active, Boolean unassigned, LocalDate asOf) {

        findSchool(schoolId);

        List<TeacherProfile> teachers = (active == null)
                ? teacherProfileRepository.findAllBySchoolId(schoolId)
                : teacherProfileRepository.findAllBySchoolIdAndActive(schoolId, active);

        if (Boolean.TRUE.equals(unassigned)) {
            LocalDate date = (asOf != null) ? asOf : LocalDate.now(clock);
            Set<Long> assigned = new HashSet<>(
                    teacherAssignmentRepository.findTeacherIdsWithAssignmentActiveOn(schoolId, date));
            assigned.addAll(
                    classTeacherAssignmentRepository.findTeacherIdsWithAssignmentActiveOn(schoolId, date));
            teachers = teachers.stream().filter(t -> !assigned.contains(t.getId())).toList();
        }

        return teachers.stream().map(this::convertToResponse).toList();
    }

    // UPDATE TEACHER
    @Transactional
    public TeacherResponse updateTeacher(Long schoolId, Long teacherId, UpdateTeacherRequest request) {

        TeacherProfile teacher = findTeacher(schoolId, teacherId);
        String employeeNumber = userService.normalizeOptional(request.getEmployeeNumber());

        if (employeeNumber != null
                && teacherProfileRepository.existsBySchool_IdAndEmployeeNumberAndIdNot(
                        schoolId, employeeNumber, teacherId)) {
            throw new DuplicateResourceException(
                    "Employee number " + employeeNumber + " already exists in this school."
            );
        }

        userService.updateUser(
                teacher.getUser(), request.getFullName(), request.getEmail(), request.getPhone());
        teacher.setEmployeeNumber(employeeNumber);

        // flush so unique violations surface here, inside the request
        teacherProfileRepository.flush();
        return convertToResponse(teacher);
    }

    // ACTIVATE / DEACTIVATE TEACHER
    // Existing assignments are kept as history; only new assignments are blocked.
    @Transactional
    public TeacherResponse updateActiveStatus(Long schoolId, Long teacherId, boolean active) {
        TeacherProfile teacher = findTeacher(schoolId, teacherId);
        userService.setActive(teacher.getUser(), active);
        return convertToResponse(teacher);
    }

    // ADMIN SETS A TEMPORARY PASSWORD
    @Transactional
    public void resetPassword(Long schoolId, Long teacherId, String temporaryPassword) {
        userService.setTemporaryPassword(findTeacher(schoolId, teacherId).getUser(), temporaryPassword);
    }

    private School findSchool(Long schoolId) {
        return schoolRepository.findById(schoolId)
                .orElseThrow(() -> new ResourceNotFoundException("School not found with ID: " + schoolId));
    }

    private TeacherProfile findTeacher(Long schoolId, Long teacherId) {
        findSchool(schoolId);
        return teacherProfileRepository.findByIdAndSchool_Id(teacherId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Teacher profile not found with ID: " + teacherId
                ));
    }

    private TeacherResponse convertToResponse(TeacherProfile teacher) {
        User user = teacher.getUser();
        TeacherResponse response = new TeacherResponse();
        response.setTeacherProfileId(teacher.getId());
        response.setUserId(user.getId());
        response.setSchoolId(teacher.getSchool().getId());
        response.setFullName(user.getFullName());
        response.setEmail(user.getEmail());
        response.setPhone(user.getPhone());
        response.setEmployeeNumber(teacher.getEmployeeNumber());
        response.setActive(user.isActive());
        response.setCreatedAt(user.getCreatedAt());
        return response;
    }
}
