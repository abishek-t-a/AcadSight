package com.acadsight.backend.service;

import com.acadsight.backend.TestData;
import com.acadsight.backend.dto.*;
import com.acadsight.backend.entity.*;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.InvalidRequestException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudentEnrollmentServiceTest {

    @Mock StudentEnrollmentRepository enrollmentRepository;
    @Mock StudentProfileRepository studentProfileRepository;
    @Mock ClassSectionRepository classSectionRepository;
    @Mock SchoolRepository schoolRepository;
    @Mock com.acadsight.backend.repository.EnrollmentSectionTransferRepository transferRepository;

    private StudentEnrollmentService service;
    private School school;
    private AcademicYear year2026;
    private AcademicYear year2027;
    private ClassSection sectionA;
    private ClassSection sectionB;
    private StudentProfile student;

    @BeforeEach
    void setUp() {
        service = new StudentEnrollmentService(
                enrollmentRepository, studentProfileRepository, classSectionRepository, schoolRepository,
                transferRepository, Clock.fixed(Instant.parse("2026-08-10T00:00:00Z"), ZoneOffset.UTC));
        school = TestData.school(1L);
        year2026 = TestData.year(40L, school, 2026);
        year2027 = TestData.year(41L, school, 2027);
        sectionA = TestData.section(30L, school, year2026, "Class 5", "A");
        sectionB = TestData.section(31L, school, year2026, "Class 5", "B");
        student = TestData.student(50L, school, "Charu Nair", true);
        lenient().when(schoolRepository.existsById(1L)).thenReturn(true);
        lenient().when(enrollmentRepository.saveAndFlush(any(StudentEnrollment.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private CreateStudentEnrollmentRequest createRequest(long academicYearId) {
        CreateStudentEnrollmentRequest r = new CreateStudentEnrollmentRequest();
        r.setStudentProfileId(50L);
        r.setClassSectionId(30L);
        r.setAcademicYearId(academicYearId);
        r.setRollNumber(" 7 ");
        return r;
    }

    private StudentEnrollment enrollment(long id, ClassSection section, String roll, EnrollmentStatus status) {
        StudentEnrollment e = new StudentEnrollment();
        ReflectionTestUtils.setField(e, "id", id);
        e.setStudent(student);
        e.setClassSection(section);
        e.setAcademicYear(section.getAcademicYear());
        e.setRollNumber(roll);
        e.setStatus(status);
        return e;
    }

    @Test
    void createsEnrollmentWithStudentAndSectionDetails() {
        when(studentProfileRepository.findByIdAndSchool_Id(50L, 1L)).thenReturn(Optional.of(student));
        when(classSectionRepository.findByIdAndSchoolClass_School_Id(30L, 1L)).thenReturn(Optional.of(sectionA));
        when(enrollmentRepository.existsByStudent_IdAndAcademicYear_Id(50L, 40L)).thenReturn(false);
        when(enrollmentRepository.existsByClassSection_IdAndRollNumberAndIdNot(30L, "7", -1L)).thenReturn(false);

        StudentEnrollmentResponse response = service.createEnrollment(1L, createRequest(40L));

        assertThat(response.getStudentName()).isEqualTo("Charu Nair");
        assertThat(response.getAdmissionNumber()).isEqualTo("ADM50");
        assertThat(response.getSchoolClassName()).isEqualTo("Class 5");
        assertThat(response.getSectionName()).isEqualTo("A");
        assertThat(response.getRollNumber()).isEqualTo("7");
        assertThat(response.getAcademicYearStartYear()).isEqualTo(2026);
    }

    @Test
    void rejectsAcademicYearThatDoesNotMatchSection() {
        when(studentProfileRepository.findByIdAndSchool_Id(50L, 1L)).thenReturn(Optional.of(student));
        when(classSectionRepository.findByIdAndSchoolClass_School_Id(30L, 1L)).thenReturn(Optional.of(sectionA));

        assertThatThrownBy(() -> service.createEnrollment(1L, createRequest(41L)))
                .isInstanceOf(InvalidRequestException.class);
        verify(enrollmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsInactiveStudent() {
        StudentProfile inactive = TestData.student(50L, school, "Charu Nair", false);
        when(studentProfileRepository.findByIdAndSchool_Id(50L, 1L)).thenReturn(Optional.of(inactive));
        when(classSectionRepository.findByIdAndSchoolClass_School_Id(30L, 1L)).thenReturn(Optional.of(sectionA));

        assertThatThrownBy(() -> service.createEnrollment(1L, createRequest(40L)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("inactive");
    }

    @Test
    void rejectsSecondEnrollmentInSameYearAndDuplicateRoll() {
        when(studentProfileRepository.findByIdAndSchool_Id(50L, 1L)).thenReturn(Optional.of(student));
        when(classSectionRepository.findByIdAndSchoolClass_School_Id(30L, 1L)).thenReturn(Optional.of(sectionA));
        when(enrollmentRepository.existsByStudent_IdAndAcademicYear_Id(50L, 40L)).thenReturn(true);

        assertThatThrownBy(() -> service.createEnrollment(1L, createRequest(40L)))
                .isInstanceOf(DuplicateResourceException.class);

        when(enrollmentRepository.existsByStudent_IdAndAcademicYear_Id(50L, 40L)).thenReturn(false);
        when(enrollmentRepository.existsByClassSection_IdAndRollNumberAndIdNot(30L, "7", -1L)).thenReturn(true);
        assertThatThrownBy(() -> service.createEnrollment(1L, createRequest(40L)))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("Roll number 7");
    }

    @Test
    void studentFromAnotherSchoolIsNotFound() {
        when(studentProfileRepository.findByIdAndSchool_Id(50L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createEnrollment(1L, createRequest(40L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void transfersWithinSameYearInPlace() {
        StudentEnrollment e = enrollment(5L, sectionA, "7", EnrollmentStatus.ACTIVE);
        when(enrollmentRepository.findByIdAndClassSection_SchoolClass_School_Id(5L, 1L)).thenReturn(Optional.of(e));
        when(classSectionRepository.findByIdAndSchoolClass_School_Id(31L, 1L)).thenReturn(Optional.of(sectionB));
        when(enrollmentRepository.existsByClassSection_IdAndRollNumberAndIdNot(31L, "3", 5L)).thenReturn(false);

        TransferEnrollmentRequest request = new TransferEnrollmentRequest();
        request.setClassSectionId(31L);
        request.setRollNumber("3");
        StudentEnrollmentResponse response = service.transferSection(1L, 5L, request);

        assertThat(response.getId()).isEqualTo(5L);
        assertThat(response.getSectionName()).isEqualTo("B");
        assertThat(response.getRollNumber()).isEqualTo("3");
    }

    @Test
    void transferRejectsOtherYearSameSectionAndNonActiveEnrollment() {
        StudentEnrollment e = enrollment(5L, sectionA, "7", EnrollmentStatus.ACTIVE);
        when(enrollmentRepository.findByIdAndClassSection_SchoolClass_School_Id(5L, 1L)).thenReturn(Optional.of(e));
        ClassSection nextYear = TestData.section(32L, school, year2027, "Class 5", "A");
        when(classSectionRepository.findByIdAndSchoolClass_School_Id(32L, 1L)).thenReturn(Optional.of(nextYear));
        when(classSectionRepository.findByIdAndSchoolClass_School_Id(30L, 1L)).thenReturn(Optional.of(sectionA));

        TransferEnrollmentRequest otherYear = new TransferEnrollmentRequest();
        otherYear.setClassSectionId(32L);
        otherYear.setRollNumber("1");
        assertThatThrownBy(() -> service.transferSection(1L, 5L, otherYear))
                .isInstanceOf(InvalidRequestException.class);

        TransferEnrollmentRequest same = new TransferEnrollmentRequest();
        same.setClassSectionId(30L);
        same.setRollNumber("1");
        assertThatThrownBy(() -> service.transferSection(1L, 5L, same))
                .isInstanceOf(InvalidRequestException.class);

        e.setStatus(EnrollmentStatus.WITHDRAWN);
        TransferEnrollmentRequest toB = new TransferEnrollmentRequest();
        toB.setClassSectionId(30L);
        toB.setRollNumber("1");
        assertThatThrownBy(() -> service.transferSection(1L, 5L, toB))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void statusTransitions() {
        StudentEnrollment e = enrollment(5L, sectionA, "7", EnrollmentStatus.ACTIVE);
        when(enrollmentRepository.findByIdAndClassSection_SchoolClass_School_Id(5L, 1L)).thenReturn(Optional.of(e));

        UpdateEnrollmentStatusRequest withdrawn = new UpdateEnrollmentStatusRequest();
        withdrawn.setStatus(EnrollmentStatus.WITHDRAWN);
        assertThat(service.updateStatus(1L, 5L, withdrawn).getStatus()).isEqualTo(EnrollmentStatus.WITHDRAWN);

        // WITHDRAWN -> COMPLETED is not allowed
        UpdateEnrollmentStatusRequest completed = new UpdateEnrollmentStatusRequest();
        completed.setStatus(EnrollmentStatus.COMPLETED);
        assertThatThrownBy(() -> service.updateStatus(1L, 5L, completed))
                .isInstanceOf(InvalidRequestException.class);

        // WITHDRAWN -> ACTIVE (reinstate) is allowed for an active student
        UpdateEnrollmentStatusRequest active = new UpdateEnrollmentStatusRequest();
        active.setStatus(EnrollmentStatus.ACTIVE);
        assertThat(service.updateStatus(1L, 5L, active).getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);

        // ACTIVE -> ACTIVE is a no-op and is rejected
        assertThatThrownBy(() -> service.updateStatus(1L, 5L, active))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void rosterIsOrderedNaturallyByRollNumber() {
        when(classSectionRepository.findByIdAndSchoolClass_School_Id(30L, 1L)).thenReturn(Optional.of(sectionA));
        when(enrollmentRepository.findAllByClassSection_Id(30L)).thenReturn(List.of(
                enrollment(1L, sectionA, "10", EnrollmentStatus.ACTIVE),
                enrollment(2L, sectionA, "2", EnrollmentStatus.ACTIVE),
                enrollment(3L, sectionA, "1", EnrollmentStatus.ACTIVE)));

        assertThat(service.getEnrollmentsBySection(1L, 30L, null))
                .extracting(StudentEnrollmentResponse::getRollNumber)
                .containsExactly("1", "2", "10");
    }

    @Test
    void rosterStatusFilterUsesStatusQuery() {
        when(classSectionRepository.findByIdAndSchoolClass_School_Id(30L, 1L)).thenReturn(Optional.of(sectionA));
        when(enrollmentRepository.findAllByClassSection_IdAndStatus(30L, EnrollmentStatus.WITHDRAWN))
                .thenReturn(List.of(enrollment(4L, sectionA, "5", EnrollmentStatus.WITHDRAWN)));

        assertThat(service.getEnrollmentsBySection(1L, 30L, EnrollmentStatus.WITHDRAWN)).hasSize(1);
        verify(enrollmentRepository, never()).findAllByClassSection_Id(any());
    }
}
