package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateTeacherAssignmentRequest;
import com.acadsight.backend.dto.CorrectAssignmentRequest;
import com.acadsight.backend.dto.EndAssignmentRequest;
import com.acadsight.backend.dto.ReassignAssignmentRequest;
import com.acadsight.backend.dto.TeacherAssignmentResponse;
import com.acadsight.backend.entity.ClassSection;
import com.acadsight.backend.entity.TeacherAssignment;
import com.acadsight.backend.entity.TeacherProfile;
import com.acadsight.backend.entity.Subject;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.InvalidRequestException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.ClassSectionRepository;
import com.acadsight.backend.repository.SchoolRepository;
import com.acadsight.backend.repository.TeacherAssignmentRepository;
import com.acadsight.backend.repository.TeacherProfileRepository;
import com.acadsight.backend.repository.SubjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Subject-teacher assignments are date-ranged history rows. Ranges are inclusive and a
 * null endDate means the assignment has no end yet. Overlaps are rejected here
 * with a friendly message and, as the final guard against concurrent requests,
 * by the PostgreSQL exclusion constraint (Flyway V2).
 */
@Service
public class TeacherAssignmentService {

    // Used as the upper bound when checking overlap of an open-ended range.
    private static final LocalDate OPEN_END = LocalDate.of(9999, 12, 31);

    private final TeacherAssignmentRepository assignmentRepository;
    private final TeacherProfileRepository teacherProfileRepository;
    private final SubjectRepository subjectRepository;
    private final ClassSectionRepository classSectionRepository;
    private final SchoolRepository schoolRepository;
    private final Clock clock;

    public TeacherAssignmentService(
            TeacherAssignmentRepository assignmentRepository,
            TeacherProfileRepository teacherProfileRepository,
            SubjectRepository subjectRepository,
            ClassSectionRepository classSectionRepository,
            SchoolRepository schoolRepository,
            Clock clock) {

        this.assignmentRepository = assignmentRepository;
        this.teacherProfileRepository = teacherProfileRepository;
        this.subjectRepository = subjectRepository;
        this.classSectionRepository = classSectionRepository;
        this.schoolRepository = schoolRepository;
        this.clock = clock;
    }

    // ASSIGN
    @Transactional
    public TeacherAssignmentResponse createAssignment(Long schoolId, CreateTeacherAssignmentRequest request) {

        checkSchool(schoolId);
        validateRange(request.getStartDate(), request.getEndDate());

        TeacherProfile teacher = findActiveTeacher(schoolId, request.getTeacherProfileId());

        Subject subject = subjectRepository.findByIdAndSchool_Id(request.getSubjectId(), schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Subject not found with ID: " + request.getSubjectId()
                ));

        // Serialise assignment changes for this section; the exclusion constraint is the backstop.
        ClassSection classSection = classSectionRepository
                .findByIdAndSchoolIdForUpdate(request.getClassSectionId(), schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Class section not found with ID: " + request.getClassSectionId()
                ));

        checkNoOverlap(subject.getId(), classSection.getId(), request.getStartDate(), request.getEndDate(), -1L);

        TeacherAssignment assignment = new TeacherAssignment();
        assignment.setTeacher(teacher);
        assignment.setSubject(subject);
        assignment.setClassSection(classSection);
        assignment.setStartDate(request.getStartDate());
        assignment.setEndDate(request.getEndDate());

        TeacherAssignment saved = assignmentRepository.saveAndFlush(assignment);
        return convertToResponse(loadDetailed(schoolId, saved.getId()));
    }

    // REASSIGN: closes the open assignment the day before startDate and opens a new one.
    @Transactional
    public TeacherAssignmentResponse reassign(Long schoolId, Long assignmentId, ReassignAssignmentRequest request) {

        checkSchool(schoolId);
        TeacherAssignment current = lockAssignment(schoolId, assignmentId);

        if (current.getEndDate() != null) {
            throw new InvalidRequestException("Only an open assignment can be reassigned.");
        }
        if (!request.getStartDate().isAfter(current.getStartDate())) {
            throw new InvalidRequestException(
                    "The new start date must be after the current assignment's start date."
            );
        }

        TeacherProfile newTeacher = findActiveTeacher(schoolId, request.getTeacherProfileId());

        if (newTeacher.getId().equals(current.getTeacher().getId())) {
            throw new InvalidRequestException("The assignment already belongs to this teacher.");
        }

        ClassSection classSection = current.getClassSection();

        // The old row must be written before the new one is inserted (Hibernate
        // inserts before updates when flushing), or the exclusion constraint would fire.
        current.setEndDate(request.getStartDate().minusDays(1));
        assignmentRepository.saveAndFlush(current);

        checkNoOverlap(current.getSubject().getId(), classSection.getId(), request.getStartDate(), null, -1L);

        TeacherAssignment next = new TeacherAssignment();
        next.setTeacher(newTeacher);
        next.setSubject(current.getSubject());
        next.setClassSection(classSection);
        next.setStartDate(request.getStartDate());

        TeacherAssignment saved = assignmentRepository.saveAndFlush(next);
        return convertToResponse(loadDetailed(schoolId, saved.getId()));
    }

    // END: sets the end date of an open assignment.
    @Transactional
    public TeacherAssignmentResponse endAssignment(Long schoolId, Long assignmentId, EndAssignmentRequest request) {

        checkSchool(schoolId);
        TeacherAssignment assignment = lockAssignment(schoolId, assignmentId);

        if (assignment.getEndDate() != null) {
            throw new InvalidRequestException("The assignment has already ended.");
        }
        validateRange(assignment.getStartDate(), request.getEndDate());

        assignment.setEndDate(request.getEndDate());
        assignmentRepository.saveAndFlush(assignment);
        return convertToResponse(loadDetailed(schoolId, assignmentId));
    }

    // CORRECT: fixes the teacher and/or dates of an existing row (e.g. a data-entry mistake).
    @Transactional
    public TeacherAssignmentResponse correctAssignment(Long schoolId, Long assignmentId, CorrectAssignmentRequest request) {

        checkSchool(schoolId);
        TeacherAssignment assignment = lockAssignment(schoolId, assignmentId);
        validateRange(request.getStartDate(), request.getEndDate());

        if (!assignment.getTeacher().getId().equals(request.getTeacherProfileId())) {
            assignment.setTeacher(findActiveTeacher(schoolId, request.getTeacherProfileId()));
        } else if (!assignment.getTeacher().getUser().isActive()) {
            requireClosingOnly(assignment.getStartDate(), assignment.getEndDate(), request);
        }

        checkNoOverlap(assignment.getSubject().getId(), assignment.getClassSection().getId(),
                request.getStartDate(), request.getEndDate(), assignment.getId());

        assignment.setStartDate(request.getStartDate());
        assignment.setEndDate(request.getEndDate());
        assignmentRepository.saveAndFlush(assignment);
        return convertToResponse(loadDetailed(schoolId, assignmentId));
    }

    // GET BY ID
    @Transactional(readOnly = true)
    public TeacherAssignmentResponse getAssignmentById(Long schoolId, Long assignmentId) {
        checkSchool(schoolId);
        return convertToResponse(loadDetailed(schoolId, assignmentId));
    }

    // CURRENT (or as-of) ASSIGNMENTS OF A SECTION; asOf defaults to today
    @Transactional(readOnly = true)
    public List<TeacherAssignmentResponse> getBySection(Long schoolId, Long classSectionId, Long subjectId, LocalDate asOf) {
        checkSection(schoolId, classSectionId);
        LocalDate date = (asOf != null) ? asOf : LocalDate.now(clock);
        return assignmentRepository.findAllBySectionIdActiveOn(classSectionId, date).stream()
                .filter(a -> subjectId == null || a.getSubject().getId().equals(subjectId))
                .map(this::convertToResponse)
                .toList();
    }

    // FULL HISTORY OF A SECTION (oldest first)
    @Transactional(readOnly = true)
    public List<TeacherAssignmentResponse> getHistoryBySection(Long schoolId, Long classSectionId, Long subjectId) {
        checkSection(schoolId, classSectionId);
        return assignmentRepository.findAllBySectionId(classSectionId).stream()
                .filter(a -> subjectId == null || a.getSubject().getId().equals(subjectId))
                .map(this::convertToResponse)
                .toList();
    }

    // ASSIGNMENTS OF A TEACHER (newest first); asOf = null returns the full history
    @Transactional(readOnly = true)
    public List<TeacherAssignmentResponse> getByTeacher(
            Long schoolId, Long teacherId, Long subjectId, Long classSectionId, Long academicYearId, LocalDate asOf) {

        checkSchool(schoolId);
        teacherProfileRepository.findByIdAndSchool_Id(teacherId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Teacher profile not found with ID: " + teacherId
                ));

        return assignmentRepository.findAllByTeacherId(teacherId).stream()
                .filter(a -> subjectId == null || a.getSubject().getId().equals(subjectId))
                .filter(a -> classSectionId == null || a.getClassSection().getId().equals(classSectionId))
                .filter(a -> academicYearId == null
                        || a.getClassSection().getAcademicYear().getId().equals(academicYearId))
                .filter(a -> asOf == null || a.isActiveOn(asOf))
                .map(this::convertToResponse)
                .toList();
    }

    private void checkSchool(Long schoolId) {
        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException("School not found with ID: " + schoolId);
        }
    }

    private void checkSection(Long schoolId, Long classSectionId) {
        checkSchool(schoolId);
        classSectionRepository.findByIdAndSchoolClass_School_Id(classSectionId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Class section not found with ID: " + classSectionId
                ));
    }

    // Inactive teachers cannot receive assignments.
    private TeacherProfile findActiveTeacher(Long schoolId, Long teacherId) {
        TeacherProfile teacher = teacherProfileRepository.findByIdAndSchool_Id(teacherId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Teacher profile not found with ID: " + teacherId
                ));
        if (!teacher.getUser().isActive()) {
            throw new InvalidRequestException("An inactive teacher cannot be assigned.");
        }
        return teacher;
    }

    private TeacherAssignment lockAssignment(Long schoolId, Long assignmentId) {
        return assignmentRepository.findByIdAndSchoolIdForUpdate(assignmentId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Teacher assignment not found with ID: " + assignmentId
                ));
    }

    private TeacherAssignment loadDetailed(Long schoolId, Long assignmentId) {
        return assignmentRepository.findDetailedById(assignmentId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Teacher assignment not found with ID: " + assignmentId
                ));
    }

    // An inactive teacher's assignment may be closed or shortened, never extended or reopened.
    private void requireClosingOnly(LocalDate startDate, LocalDate endDate, CorrectAssignmentRequest request) {
        boolean closes = request.getStartDate().equals(startDate)
                && request.getEndDate() != null
                && (endDate == null || !request.getEndDate().isAfter(endDate));
        if (!closes) {
            throw new InvalidRequestException("An inactive teacher's assignment can only be closed or shortened.");
        }
    }

    private void validateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null) {
            throw new InvalidRequestException("Start date is required.");
        }
        if (endDate != null && endDate.isBefore(startDate)) {
            throw new InvalidRequestException("End date must not be before the start date.");
        }
    }

    private void checkNoOverlap(Long subjectId, Long classSectionId, LocalDate startDate, LocalDate endDate, Long excludeId) {
        LocalDate effectiveEnd = (endDate != null) ? endDate : OPEN_END;
        if (assignmentRepository.countOverlapping(subjectId, classSectionId, startDate, effectiveEnd, excludeId) > 0) {
            throw new DuplicateResourceException(
                    "This subject already has a teacher assigned for the overlapping period in this section."
            );
        }
    }

    // ENTITY TO RESPONSE DTO (expects the associations to be loaded by the fetch-join queries)
    private TeacherAssignmentResponse convertToResponse(TeacherAssignment assignment) {
        ClassSection section = assignment.getClassSection();
        TeacherAssignmentResponse response = new TeacherAssignmentResponse();
        response.setId(assignment.getId());
        response.setSchoolId(assignment.getTeacher().getSchool().getId());
        response.setTeacherProfileId(assignment.getTeacher().getId());
        response.setTeacherName(assignment.getTeacher().getUser().getFullName());
        response.setSubjectId(assignment.getSubject().getId());
        response.setSubjectName(assignment.getSubject().getName());
        response.setClassSectionId(section.getId());
        response.setSectionName(section.getName());
        response.setSchoolClassId(section.getSchoolClass().getId());
        response.setSchoolClassName(section.getSchoolClass().getName());
        response.setAcademicYearId(section.getAcademicYear().getId());
        response.setAcademicYearStartYear(section.getAcademicYear().getStartYear());
        response.setAcademicYearEndYear(section.getAcademicYear().getEndYear());
        response.setStartDate(assignment.getStartDate());
        response.setEndDate(assignment.getEndDate());
        response.setCurrent(assignment.isActiveOn(LocalDate.now(clock)));
        return response;
    }
}
