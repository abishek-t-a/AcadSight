package com.acadsight.backend.service;

import com.acadsight.backend.dto.SectionTransferResponse;
import com.acadsight.backend.entity.AcademicYear;
import com.acadsight.backend.entity.EnrollmentSectionTransfer;
import com.acadsight.backend.repository.EnrollmentSectionTransferRepository;
import com.acadsight.backend.security.CurrentUser;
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

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Enrollment lifecycle. One enrollment per student per academic year.
 *
 * A same-year section transfer updates the enrollment row in place and appends a row
 * to enrollment_section_transfers. "Which section was the student in on date X" must
 * be answered from that history, not from the current section.
 */
@Service
public class StudentEnrollmentService {

    private final StudentEnrollmentRepository enrollmentRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final ClassSectionRepository classSectionRepository;
    private final SchoolRepository schoolRepository;
    private final EnrollmentSectionTransferRepository transferRepository;
    private final Clock clock;

    public StudentEnrollmentService(
            StudentEnrollmentRepository enrollmentRepository,
            StudentProfileRepository studentProfileRepository,
            ClassSectionRepository classSectionRepository,
            SchoolRepository schoolRepository,
            EnrollmentSectionTransferRepository transferRepository,
            Clock clock) {
        this.transferRepository = transferRepository;
        this.clock = clock;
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

        // recorded before the row changes, so it captures the previous section and roll number
        transferRepository.save(new EnrollmentSectionTransfer(enrollment, target, rollNumber,
                effectiveDate(enrollment, request.getEffectiveDate()), CurrentUser.idOrNull()));

        enrollment.setClassSection(target);
        enrollment.setRollNumber(rollNumber);
        enrollmentRepository.saveAndFlush(enrollment);
        return convertToResponse(enrollment);
    }

    // SECTION CHANGES OF ONE ENROLLMENT, oldest first
    @Transactional(readOnly = true)
    public List<SectionTransferResponse> getTransfers(Long schoolId, Long enrollmentId) {
        checkSchool(schoolId);
        findEnrollment(schoolId, enrollmentId);
        return transferRepository.findAllByEnrollment_IdOrderByEffectiveDateAscIdAsc(enrollmentId).stream()
                .map(t -> new SectionTransferResponse(t.getId(), t.getAcademicYearId(),
                        t.getFromSection().getId(), t.getFromSection().getName(),
                        t.getToSection().getId(), t.getToSection().getName(),
                        t.getFromRollNumber(), t.getToRollNumber(), t.getEffectiveDate(),
                        t.getTransferredByUserId(), t.getRecordedAt()))
                .toList();
    }

    // Defaults to today, kept inside the academic year. Future changes are not scheduled.
    private LocalDate effectiveDate(StudentEnrollment enrollment, LocalDate requested) {
        AcademicYear year = enrollment.getAcademicYear();
        LocalDate today = LocalDate.now(clock);
        LocalDate latest = today.isBefore(year.getStartDate()) ? year.getStartDate()
                : today.isAfter(year.getEndDate()) ? year.getEndDate() : today;
        LocalDate date = (requested != null) ? requested : latest;

        if (date.isBefore(year.getStartDate()) || date.isAfter(latest)) {
            throw new InvalidRequestException(
                    "The effective date must be within the academic year and not in the future.");
        }
        boolean beforeLastTransfer = transferRepository
                .findFirstByEnrollment_IdOrderByEffectiveDateDescIdDesc(enrollment.getId())
                .map(last -> date.isBefore(last.getEffectiveDate()))
                .orElse(false);
        if (beforeLastTransfer) {
            throw new InvalidRequestException("The effective date is before the previous transfer.");
        }
        return date;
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
