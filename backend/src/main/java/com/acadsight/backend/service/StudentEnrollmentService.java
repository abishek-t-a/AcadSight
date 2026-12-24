package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateStudentEnrollmentRequest;
import com.acadsight.backend.dto.StudentEnrollmentResponse;
import com.acadsight.backend.dto.TransferEnrollmentRequest;
import com.acadsight.backend.dto.UpdateEnrollmentStatusRequest;
import com.acadsight.backend.entity.ClassSection;
import com.acadsight.backend.entity.EnrollmentStatus;
import com.acadsight.backend.entity.StudentEnrollment;
import com.acadsight.backend.entity.StudentProfile;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.InvalidRequestException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.ClassSectionRepository;
import com.acadsight.backend.repository.SchoolRepository;
import com.acadsight.backend.repository.StudentEnrollmentRepository;
import com.acadsight.backend.repository.StudentProfileRepository;
import com.acadsight.backend.util.NaturalOrderComparator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/**
 * Enrollment lifecycle. One enrollment per student per academic year.
 *
 * A same-year section transfer updates the enrollment row IN PLACE (the row id is
 * kept) and does not record which section the student used to be in. Anything that
 * needs "which section was the student in on date X" (section analytics, attendance)
 * must therefore not be derived from the enrollment's current section; see
 * docs/FUTURE_COMPATIBILITY.md.
 */
@Service
public class StudentEnrollmentService {

    private final StudentEnrollmentRepository enrollmentRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final ClassSectionRepository classSectionRepository;
    private final SchoolRepository schoolRepository;

    public StudentEnrollmentService(
            StudentEnrollmentRepository enrollmentRepository,
            StudentProfileRepository studentProfileRepository,
            ClassSectionRepository classSectionRepository,
            SchoolRepository schoolRepository) {
        this.enrollmentRepository = enrollmentRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.classSectionRepository = classSectionRepository;
        this.schoolRepository = schoolRepository;
    }

    // CREATE STUDENT ENROLLMENT
    @Transactional
    public StudentEnrollmentResponse createEnrollment(
            Long schoolId, CreateStudentEnrollmentRequest request) {

        checkSchool(schoolId);

        StudentProfile student = findStudent(schoolId, request.getStudentProfileId());
        ClassSection classSection = findSection(schoolId, request.getClassSectionId());

        // Wrong-school and unknown ids are both 404 (via the scoped finders above).
        if (!classSection.getAcademicYear().getId().equals(request.getAcademicYearId())) {
            throw new InvalidRequestException(
                    "Academic year does not match the class section's academic year."
            );
        }

        if (!student.getUser().isActive()) {
            throw new InvalidRequestException("An inactive student cannot be enrolled.");
        }

        if (enrollmentRepository.existsByStudent_IdAndAcademicYear_Id(
                student.getId(), classSection.getAcademicYear().getId())) {
            throw new DuplicateResourceException(
                    "Student already has an enrollment for this academic year."
            );
        }

        String rollNumber = request.getRollNumber().trim();
        checkRollNumberFree(classSection.getId(), rollNumber, -1L);

        StudentEnrollment enrollment = new StudentEnrollment();
        enrollment.setStudent(student);
        enrollment.setClassSection(classSection);
        enrollment.setAcademicYear(classSection.getAcademicYear());
        enrollment.setRollNumber(rollNumber);

        // flush so a concurrent duplicate is reported by the DB constraint within this request
        StudentEnrollment saved = enrollmentRepository.saveAndFlush(enrollment);
        return convertToResponse(saved);
    }

    // GET ENROLLMENT BY ID
    @Transactional(readOnly = true)
    public StudentEnrollmentResponse getEnrollmentById(Long schoolId, Long enrollmentId) {
        checkSchool(schoolId);
        return convertToResponse(findEnrollment(schoolId, enrollmentId));
    }

    // STUDENT ENROLLMENT HISTORY (newest academic year first)
    @Transactional(readOnly = true)
    public List<StudentEnrollmentResponse> getEnrollmentsByStudent(Long schoolId, Long studentId) {
        checkSchool(schoolId);
        findStudent(schoolId, studentId);
        return enrollmentRepository.findHistoryByStudentId(studentId).stream()
                .map(this::convertToResponse)
                .toList();
    }

    // ROSTER OF A SECTION, optionally filtered by status; ordered by roll number (natural)
    @Transactional(readOnly = true)
    public List<StudentEnrollmentResponse> getEnrollmentsBySection(
            Long schoolId, Long classSectionId, EnrollmentStatus status) {

        checkSchool(schoolId);
        findSection(schoolId, classSectionId);

        List<StudentEnrollment> enrollments = (status == null)
                ? enrollmentRepository.findAllByClassSection_Id(classSectionId)
                : enrollmentRepository.findAllByClassSection_IdAndStatus(classSectionId, status);

        return enrollments.stream()
                .sorted(Comparator.comparing(StudentEnrollment::getRollNumber, NaturalOrderComparator.INSTANCE))
                .map(this::convertToResponse)
                .toList();
    }

    // TRANSFER TO ANOTHER SECTION OF THE SAME ACADEMIC YEAR
    @Transactional
    public StudentEnrollmentResponse transferSection(
            Long schoolId, Long enrollmentId, TransferEnrollmentRequest request) {

        checkSchool(schoolId);
        StudentEnrollment enrollment = findEnrollment(schoolId, enrollmentId);
        ClassSection target = findSection(schoolId, request.getClassSectionId());

        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            throw new InvalidRequestException("Only an active enrollment can be transferred.");
        }
        if (!target.getAcademicYear().getId().equals(enrollment.getAcademicYear().getId())) {
            throw new InvalidRequestException(
                    "The target section belongs to a different academic year."
            );
        }
        if (target.getId().equals(enrollment.getClassSection().getId())) {
            throw new InvalidRequestException("The student is already in this section.");
        }

        String rollNumber = request.getRollNumber().trim();
        checkRollNumberFree(target.getId(), rollNumber, enrollment.getId());

        enrollment.setClassSection(target);
        enrollment.setRollNumber(rollNumber);
        enrollmentRepository.saveAndFlush(enrollment);
        return convertToResponse(enrollment);
    }

    // UPDATE STATUS: ACTIVE -> COMPLETED/WITHDRAWN, and COMPLETED/WITHDRAWN -> ACTIVE (reinstate)
    @Transactional
    public StudentEnrollmentResponse updateStatus(
            Long schoolId, Long enrollmentId, UpdateEnrollmentStatusRequest request) {

        checkSchool(schoolId);
        StudentEnrollment enrollment = findEnrollment(schoolId, enrollmentId);
        EnrollmentStatus from = enrollment.getStatus();
        EnrollmentStatus to = request.getStatus();

        boolean allowed = (from == EnrollmentStatus.ACTIVE && to != EnrollmentStatus.ACTIVE)
                || (from != EnrollmentStatus.ACTIVE && to == EnrollmentStatus.ACTIVE);

        if (!allowed) {
            throw new InvalidRequestException(
                    "Enrollment status cannot change from " + from + " to " + to + "."
            );
        }
        if (to == EnrollmentStatus.ACTIVE && !enrollment.getStudent().getUser().isActive()) {
            throw new InvalidRequestException("An inactive student's enrollment cannot be reinstated.");
        }

        enrollment.setStatus(to);
        return convertToResponse(enrollment);
    }

    private void checkSchool(Long schoolId) {
        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException("School not found with ID: " + schoolId);
        }
    }

    private StudentProfile findStudent(Long schoolId, Long studentId) {
        return studentProfileRepository.findByIdAndSchool_Id(studentId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Student profile not found with ID: " + studentId
                ));
    }

    private ClassSection findSection(Long schoolId, Long sectionId) {
        return classSectionRepository.findByIdAndSchoolClass_School_Id(sectionId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Class section not found with ID: " + sectionId
                ));
    }

    private StudentEnrollment findEnrollment(Long schoolId, Long enrollmentId) {
        return enrollmentRepository.findByIdAndClassSection_SchoolClass_School_Id(enrollmentId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Enrollment not found with ID: " + enrollmentId
                ));
    }

    private void checkRollNumberFree(Long sectionId, String rollNumber, Long excludeEnrollmentId) {
        if (enrollmentRepository.existsByClassSection_IdAndRollNumberAndIdNot(
                sectionId, rollNumber, excludeEnrollmentId)) {
            throw new DuplicateResourceException(
                    "Roll number " + rollNumber + " is already assigned in this section."
            );
        }
    }

    // ENTITY TO RESPONSE DTO
    private StudentEnrollmentResponse convertToResponse(StudentEnrollment enrollment) {
        StudentProfile student = enrollment.getStudent();
        ClassSection section = enrollment.getClassSection();

        StudentEnrollmentResponse response = new StudentEnrollmentResponse();
        response.setId(enrollment.getId());
        response.setStudentProfileId(student.getId());
        response.setStudentName(student.getUser().getFullName());
        response.setAdmissionNumber(student.getAdmissionNumber());
        response.setSchoolId(student.getSchool().getId());
        response.setClassSectionId(section.getId());
        response.setSectionName(section.getName());
        response.setSchoolClassId(section.getSchoolClass().getId());
        response.setSchoolClassName(section.getSchoolClass().getName());
        response.setAcademicYearId(enrollment.getAcademicYear().getId());
        response.setAcademicYearStartYear(enrollment.getAcademicYear().getStartYear());
        response.setAcademicYearEndYear(enrollment.getAcademicYear().getEndYear());
        response.setRollNumber(enrollment.getRollNumber());
        response.setStatus(enrollment.getStatus());
        response.setEnrolledAt(enrollment.getEnrolledAt());
        return response;
    }
}
