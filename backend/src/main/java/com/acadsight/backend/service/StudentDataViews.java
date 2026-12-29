package com.acadsight.backend.service;

import com.acadsight.backend.dto.StudentEnrollmentResponse;
import com.acadsight.backend.dto.StudentResponse;
import com.acadsight.backend.entity.EnrollmentStatus;
import com.acadsight.backend.security.AccessPolicy;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Data minimisation for student information. Access itself is decided by
 * AccessPolicy; this trims what a non-admin caller receives.
 */
@Service
public class StudentDataViews {

    private final StudentService studentService;
    private final StudentEnrollmentService enrollmentService;
    private final AccessPolicy access;

    public StudentDataViews(StudentService studentService, StudentEnrollmentService enrollmentService,
                            AccessPolicy access) {
        this.studentService = studentService;
        this.enrollmentService = enrollmentService;
        this.access = access;
    }

    /** Admin and class teacher see everything; a subject teacher sees names and roll numbers of active students. */
    public List<StudentEnrollmentResponse> roster(Long schoolId, Long sectionId, EnrollmentStatus status) {
        List<StudentEnrollmentResponse> roster =
                enrollmentService.getEnrollmentsBySection(schoolId, sectionId, status);
        if (access.isAdmin() || access.isClassTeacher(sectionId)) {
            return roster;
        }
        return roster.stream()
                .filter(e -> e.getStatus() == EnrollmentStatus.ACTIVE)
                .peek(e -> {
                    e.setAdmissionNumber(null);
                    e.setEnrolledAt(null);
                })
                .toList();
    }

    public StudentResponse student(Long schoolId, Long studentId) {
        StudentResponse response = studentService.getStudentById(schoolId, studentId);
        if (!access.isAdmin() && !access.isStudentSelf(studentId)) {
            response.setUserId(null);
            response.setCreatedAt(null);
        }
        return response;
    }

    /** A class teacher sees only the enrollments in sections they are class teacher of. */
    public List<StudentEnrollmentResponse> history(Long schoolId, Long studentId) {
        List<StudentEnrollmentResponse> history = enrollmentService.getEnrollmentsByStudent(schoolId, studentId);
        if (access.isAdmin() || access.isStudentSelf(studentId)) {
            return history;
        }
        return history.stream().filter(e -> access.isClassTeacher(e.getClassSectionId())).toList();
    }
}
