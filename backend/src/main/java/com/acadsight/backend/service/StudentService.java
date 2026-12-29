package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateStudentRequest;
import com.acadsight.backend.dto.StudentResponse;
import com.acadsight.backend.dto.UpdateStudentRequest;
import com.acadsight.backend.entity.RoleName;
import com.acadsight.backend.entity.School;
import com.acadsight.backend.entity.StudentProfile;
import com.acadsight.backend.entity.User;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.SchoolRepository;
import com.acadsight.backend.repository.StudentProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StudentService {

    private final StudentProfileRepository studentProfileRepository;
    private final SchoolRepository schoolRepository;
    private final UserService userService;

    public StudentService(
            StudentProfileRepository studentProfileRepository,
            SchoolRepository schoolRepository,
            UserService userService) {
        this.studentProfileRepository = studentProfileRepository;
        this.schoolRepository = schoolRepository;
        this.userService = userService;
    }

    // CREATE STUDENT (user + STUDENT role + profile)
    @Transactional
    public StudentResponse createStudent(Long schoolId, CreateStudentRequest request) {

        School school = findSchool(schoolId);
        String admissionNumber = request.getAdmissionNumber().trim();

        if (studentProfileRepository.existsBySchool_IdAndAdmissionNumber(schoolId, admissionNumber)) {
            throw new DuplicateResourceException(
                    "Admission number " + admissionNumber + " already exists in this school."
            );
        }

        User user = userService.createUser(
                school, request.getFullName(), request.getEmail(), request.getPhone(),
                request.getPassword(), RoleName.STUDENT
        );

        StudentProfile student = new StudentProfile();
        student.setUser(user);
        student.setSchool(school);
        student.setAdmissionNumber(admissionNumber);

        return convertToResponse(studentProfileRepository.save(student));
    }

    // GET STUDENT BY ID
    @Transactional(readOnly = true)
    public StudentResponse getStudentById(Long schoolId, Long studentId) {
        return convertToResponse(findStudent(schoolId, studentId));
    }

    // LIST STUDENTS (active: null = all)
    @Transactional(readOnly = true)
    public List<StudentResponse> getStudents(Long schoolId, Boolean active) {

        findSchool(schoolId);

        List<StudentProfile> students = (active == null)
                ? studentProfileRepository.findAllBySchoolId(schoolId)
                : studentProfileRepository.findAllBySchoolIdAndActive(schoolId, active);

        return students.stream().map(this::convertToResponse).toList();
    }

    // UPDATE STUDENT
    @Transactional
    public StudentResponse updateStudent(Long schoolId, Long studentId, UpdateStudentRequest request) {

        StudentProfile student = findStudent(schoolId, studentId);
        String admissionNumber = request.getAdmissionNumber().trim();

        if (studentProfileRepository.existsBySchool_IdAndAdmissionNumberAndIdNot(
                schoolId, admissionNumber, studentId)) {
            throw new DuplicateResourceException(
                    "Admission number " + admissionNumber + " already exists in this school."
            );
        }

        userService.updateUser(
                student.getUser(), request.getFullName(), request.getEmail(), request.getPhone());
        student.setAdmissionNumber(admissionNumber);

        studentProfileRepository.flush();
        return convertToResponse(student);
    }

    // ACTIVATE / DEACTIVATE STUDENT
    // Existing enrollments are kept as history; only new enrollments are blocked.
    @Transactional
    public StudentResponse updateActiveStatus(Long schoolId, Long studentId, boolean active) {
        StudentProfile student = findStudent(schoolId, studentId);
        userService.setActive(student.getUser(), active);
        return convertToResponse(student);
    }

    // ADMIN SETS A TEMPORARY PASSWORD
    @Transactional
    public void resetPassword(Long schoolId, Long studentId, String temporaryPassword) {
        userService.setTemporaryPassword(findStudent(schoolId, studentId).getUser(), temporaryPassword);
    }

    private School findSchool(Long schoolId) {
        return schoolRepository.findById(schoolId)
                .orElseThrow(() -> new ResourceNotFoundException("School not found with ID: " + schoolId));
    }

    private StudentProfile findStudent(Long schoolId, Long studentId) {
        findSchool(schoolId);
        return studentProfileRepository.findByIdAndSchool_Id(studentId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Student profile not found with ID: " + studentId
                ));
    }

    private StudentResponse convertToResponse(StudentProfile student) {
        User user = student.getUser();
        StudentResponse response = new StudentResponse();
        response.setStudentProfileId(student.getId());
        response.setUserId(user.getId());
        response.setSchoolId(student.getSchool().getId());
        response.setFullName(user.getFullName());
        response.setEmail(user.getEmail());
        response.setPhone(user.getPhone());
        response.setAdmissionNumber(student.getAdmissionNumber());
        response.setActive(user.isActive());
        response.setCreatedAt(user.getCreatedAt());
        return response;
    }
}
