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
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeacherAssignmentServiceTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-08-10T00:00:00Z"), ZoneOffset.UTC);

    @Mock TeacherAssignmentRepository assignmentRepository;
    @Mock TeacherProfileRepository teacherProfileRepository;
    @Mock SubjectRepository subjectRepository;
    @Mock ClassSectionRepository classSectionRepository;
    @Mock SchoolRepository schoolRepository;

    private TeacherAssignmentService service;

    private School school;
    private TeacherProfile teacherA;
    private TeacherProfile teacherB;
    private Subject maths;
    private ClassSection section;

    @BeforeEach
    void setUp() {
        service = new TeacherAssignmentService(assignmentRepository, teacherProfileRepository,
                subjectRepository, classSectionRepository, schoolRepository, CLOCK);
        school = TestData.school(1L);
        teacherA = TestData.teacher(10L, school, "Asha Rao", true);
        teacherB = TestData.teacher(11L, school, "Bala Iyer", true);
        maths = TestData.subject(20L, school, "Maths");
        section = TestData.section(30L, school, TestData.year(40L, school, 2026), "Class 5", "A");
        lenient().when(schoolRepository.existsById(1L)).thenReturn(true);
        lenient().when(assignmentRepository.saveAndFlush(any(TeacherAssignment.class)))
                .thenAnswer(inv -> {
                    TeacherAssignment a = inv.getArgument(0);
                    if (a.getId() == null) {
                        ReflectionTestUtils.setField(a, "id", 99L);
                    }
                    return a;
                });
    }

    private TeacherAssignment assignment(long id, TeacherProfile teacher, LocalDate start, LocalDate end) {
        TeacherAssignment a = new TeacherAssignment();
        ReflectionTestUtils.setField(a, "id", id);
        a.setTeacher(teacher);
        a.setSubject(maths);
        a.setClassSection(section);
        a.setStartDate(start);
        a.setEndDate(end);
        return a;
    }

    private CreateTeacherAssignmentRequest createRequest(LocalDate start, LocalDate end) {
        CreateTeacherAssignmentRequest r = new CreateTeacherAssignmentRequest();
        r.setTeacherProfileId(10L);
        r.setSubjectId(20L);
        r.setClassSectionId(30L);
        r.setStartDate(start);
        r.setEndDate(end);
        return r;
    }

    private void stubCreateLookups() {
        when(teacherProfileRepository.findByIdAndSchool_Id(10L, 1L)).thenReturn(Optional.of(teacherA));
        when(subjectRepository.findByIdAndSchool_Id(20L, 1L)).thenReturn(Optional.of(maths));
        when(classSectionRepository.findByIdAndSchoolIdForUpdate(30L, 1L)).thenReturn(Optional.of(section));
    }

    @Test
    void createsAssignmentWithDisplayInformation() {
        stubCreateLookups();
        when(assignmentRepository.countOverlapping(anyLong(), anyLong(), any(), any(), anyLong())).thenReturn(0L);
        when(assignmentRepository.findDetailedById(99L, 1L)).thenAnswer(inv ->
                Optional.of(assignment(99L, teacherA, LocalDate.of(2026, 6, 1), null)));

        TeacherAssignmentResponse response =
                service.createAssignment(1L, createRequest(LocalDate.of(2026, 6, 1), null));

        assertThat(response.getTeacherName()).isEqualTo("Asha Rao");
        assertThat(response.getSubjectName()).isEqualTo("Maths");
        assertThat(response.getSchoolClassName()).isEqualTo("Class 5");
        assertThat(response.getSectionName()).isEqualTo("A");
        assertThat(response.getAcademicYearStartYear()).isEqualTo(2026);
        assertThat(response.isCurrent()).isTrue();
    }

    @Test
    void rejectsInactiveTeacher() {
        TeacherProfile inactive = TestData.teacher(10L, school, "Asha Rao", false);
        when(teacherProfileRepository.findByIdAndSchool_Id(10L, 1L)).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> service.createAssignment(1L, createRequest(LocalDate.of(2026, 6, 1), null)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("inactive");
        verify(assignmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsEndDateBeforeStartDate() {
        assertThatThrownBy(() -> service.createAssignment(1L,
                createRequest(LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 9))))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void rejectsOverlappingPeriod() {
        stubCreateLookups();
        when(assignmentRepository.countOverlapping(anyLong(), anyLong(), any(), any(), anyLong())).thenReturn(1L);

        assertThatThrownBy(() -> service.createAssignment(1L, createRequest(LocalDate.of(2026, 6, 1), null)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(assignmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void sameDayRangeIsValid() {
        stubCreateLookups();
        when(assignmentRepository.countOverlapping(anyLong(), anyLong(), any(), any(), anyLong())).thenReturn(0L);
        when(assignmentRepository.findDetailedById(99L, 1L)).thenReturn(
                Optional.of(assignment(99L, teacherA, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 1))));

        TeacherAssignmentResponse response = service.createAssignment(1L,
                createRequest(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 1)));

        assertThat(response.getStartDate()).isEqualTo(response.getEndDate());
    }

    @Test
    void reassignClosesOldRowTheDayBeforeAndOpensNewRow() {
        TeacherAssignment current = assignment(5L, teacherA, LocalDate.of(2026, 6, 1), null);
        when(assignmentRepository.findByIdAndSchoolIdForUpdate(5L, 1L)).thenReturn(Optional.of(current));
        when(teacherProfileRepository.findByIdAndSchool_Id(11L, 1L)).thenReturn(Optional.of(teacherB));
        when(assignmentRepository.countOverlapping(anyLong(), anyLong(), any(), any(), anyLong())).thenReturn(0L);
        when(assignmentRepository.findDetailedById(99L, 1L)).thenReturn(
                Optional.of(assignment(99L, teacherB, LocalDate.of(2026, 9, 1), null)));

        ReassignAssignmentRequest request = new ReassignAssignmentRequest();
        request.setTeacherProfileId(11L);
        request.setStartDate(LocalDate.of(2026, 9, 1));

        TeacherAssignmentResponse response = service.reassign(1L, 5L, request);

        assertThat(current.getEndDate()).isEqualTo(LocalDate.of(2026, 8, 31));
        assertThat(response.getTeacherName()).isEqualTo("Bala Iyer");
        // the old row must be flushed before the new row is inserted
        var order = inOrder(assignmentRepository);
        order.verify(assignmentRepository).saveAndFlush(current);
        order.verify(assignmentRepository).saveAndFlush(argThat(a -> a != current && a.getEndDate() == null));
    }

    @Test
    void reassignRejectsAlreadyEndedAssignment() {
        TeacherAssignment ended = assignment(5L, teacherA, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 7, 1));
        when(assignmentRepository.findByIdAndSchoolIdForUpdate(5L, 1L)).thenReturn(Optional.of(ended));

        ReassignAssignmentRequest request = new ReassignAssignmentRequest();
        request.setTeacherProfileId(11L);
        request.setStartDate(LocalDate.of(2026, 9, 1));

        assertThatThrownBy(() -> service.reassign(1L, 5L, request))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void reassignRejectsStartNotAfterCurrentStartAndSameTeacher() {
        TeacherAssignment current = assignment(5L, teacherA, LocalDate.of(2026, 6, 1), null);
        when(assignmentRepository.findByIdAndSchoolIdForUpdate(5L, 1L)).thenReturn(Optional.of(current));

        ReassignAssignmentRequest tooEarly = new ReassignAssignmentRequest();
        tooEarly.setTeacherProfileId(11L);
        tooEarly.setStartDate(LocalDate.of(2026, 6, 1));
        assertThatThrownBy(() -> service.reassign(1L, 5L, tooEarly))
                .isInstanceOf(InvalidRequestException.class);

        when(teacherProfileRepository.findByIdAndSchool_Id(10L, 1L)).thenReturn(Optional.of(teacherA));
        ReassignAssignmentRequest sameTeacher = new ReassignAssignmentRequest();
        sameTeacher.setTeacherProfileId(10L);
        sameTeacher.setStartDate(LocalDate.of(2026, 9, 1));
        assertThatThrownBy(() -> service.reassign(1L, 5L, sameTeacher))
                .isInstanceOf(InvalidRequestException.class);
        assertThat(current.getEndDate()).isNull();
    }

    @Test
    void endSetsEndDateOnOpenAssignmentOnly() {
        TeacherAssignment open = assignment(5L, teacherA, LocalDate.of(2026, 6, 1), null);
        when(assignmentRepository.findByIdAndSchoolIdForUpdate(5L, 1L)).thenReturn(Optional.of(open));
        when(assignmentRepository.findDetailedById(5L, 1L)).thenReturn(Optional.of(open));

        EndAssignmentRequest request = new EndAssignmentRequest();
        request.setEndDate(LocalDate.of(2026, 7, 31));
        TeacherAssignmentResponse response = service.endAssignment(1L, 5L, request);

        assertThat(response.getEndDate()).isEqualTo(LocalDate.of(2026, 7, 31));
        assertThat(response.isCurrent()).isFalse();
        assertThatThrownBy(() -> service.endAssignment(1L, 5L, request))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void endRejectsDateBeforeStart() {
        TeacherAssignment open = assignment(5L, teacherA, LocalDate.of(2026, 6, 1), null);
        when(assignmentRepository.findByIdAndSchoolIdForUpdate(5L, 1L)).thenReturn(Optional.of(open));
        EndAssignmentRequest request = new EndAssignmentRequest();
        request.setEndDate(LocalDate.of(2026, 5, 31));

        assertThatThrownBy(() -> service.endAssignment(1L, 5L, request))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void wrongSchoolAndMissingAssignmentGiveIdenticalNotFound() {
        when(assignmentRepository.findDetailedById(7L, 1L)).thenReturn(Optional.empty());
        when(assignmentRepository.findDetailedById(8L, 1L)).thenReturn(Optional.empty());

        Throwable missing = org.assertj.core.api.Assertions.catchThrowable(() -> service.getAssignmentById(1L, 7L));
        Throwable otherSchools = org.assertj.core.api.Assertions.catchThrowable(() -> service.getAssignmentById(1L, 8L));

        assertThat(missing).isInstanceOf(ResourceNotFoundException.class);
        assertThat(otherSchools).isInstanceOf(ResourceNotFoundException.class);
        assertThat(missing.getMessage().replace("7", "N")).isEqualTo(otherSchools.getMessage().replace("8", "N"));
    }

    @Test
    void sectionLookupDefaultsToToday() {
        when(classSectionRepository.findByIdAndSchoolClass_School_Id(30L, 1L)).thenReturn(Optional.of(section));
        when(assignmentRepository.findAllBySectionIdActiveOn(30L, LocalDate.of(2026, 8, 10)))
                .thenReturn(java.util.List.of(assignment(5L, teacherA, LocalDate.of(2026, 6, 1), null)));

        assertThat(service.getBySection(1L, 30L, null, null)).hasSize(1);
        verify(assignmentRepository).findAllBySectionIdActiveOn(30L, LocalDate.of(2026, 8, 10));
    }

    @Test
    void teacherLookupFiltersBySubjectAndAsOf() {
        Subject science = TestData.subject(21L, school, "Science");
        TeacherAssignment a1 = assignment(5L, teacherA, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 7, 31));
        TeacherAssignment a2 = assignment(6L, teacherA, LocalDate.of(2026, 8, 1), null);
        a2.setSubject(science);
        when(teacherProfileRepository.findByIdAndSchool_Id(10L, 1L)).thenReturn(Optional.of(teacherA));
        when(assignmentRepository.findAllByTeacherId(10L)).thenReturn(java.util.List.of(a2, a1));

        assertThat(service.getByTeacher(1L, 10L, null, null, null, null)).hasSize(2);
        assertThat(service.getByTeacher(1L, 10L, 20L, null, null, null)).extracting(TeacherAssignmentResponse::getId)
                .containsExactly(5L);
        assertThat(service.getByTeacher(1L, 10L, null, null, null, LocalDate.of(2026, 7, 1)))
                .extracting(TeacherAssignmentResponse::getId).containsExactly(5L);
        assertThat(service.getByTeacher(1L, 10L, null, 30L, 41L, null)).isEmpty();
    }
}
