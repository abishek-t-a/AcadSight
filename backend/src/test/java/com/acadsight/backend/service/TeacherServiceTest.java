package com.acadsight.backend.service;

import com.acadsight.backend.TestData;
import com.acadsight.backend.dto.CreateTeacherRequest;
import com.acadsight.backend.dto.TeacherResponse;
import com.acadsight.backend.entity.RoleName;
import com.acadsight.backend.entity.School;
import com.acadsight.backend.entity.TeacherProfile;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeacherServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-08-10T00:00:00Z"), ZoneOffset.UTC);

    @Mock TeacherProfileRepository teacherProfileRepository;
    @Mock SchoolRepository schoolRepository;
    @Mock TeacherAssignmentRepository teacherAssignmentRepository;
    @Mock ClassTeacherAssignmentRepository classTeacherAssignmentRepository;
    @Mock UserService userService;

    private TeacherService service;
    private School school;

    @BeforeEach
    void setUp() {
        service = new TeacherService(teacherProfileRepository, schoolRepository, teacherAssignmentRepository,
                classTeacherAssignmentRepository, userService, CLOCK);
        school = TestData.school(1L);
        lenient().when(schoolRepository.findById(1L)).thenReturn(Optional.of(school));
    }

    @Test
    void unassignedFilterExcludesTeachersWithSubjectOrClassTeacherAssignment() {
        TeacherProfile a = TestData.teacher(10L, school, "Asha Rao", true);
        TeacherProfile b = TestData.teacher(11L, school, "Bala Iyer", true);
        TeacherProfile c = TestData.teacher(12L, school, "Chitra Das", true);
        when(teacherProfileRepository.findAllBySchoolId(1L)).thenReturn(List.of(a, b, c));
        when(teacherAssignmentRepository.findTeacherIdsWithAssignmentActiveOn(1L, LocalDate.of(2026, 8, 10)))
                .thenReturn(List.of(10L));
        when(classTeacherAssignmentRepository.findTeacherIdsWithAssignmentActiveOn(1L, LocalDate.of(2026, 8, 10)))
                .thenReturn(List.of(11L));

        assertThat(service.getTeachers(1L, null, true, null))
                .extracting(TeacherResponse::getTeacherProfileId)
                .containsExactly(12L);
    }

    @Test
    void activeFilterUsesActiveQuery() {
        when(teacherProfileRepository.findAllBySchoolIdAndActive(1L, false))
                .thenReturn(List.of(TestData.teacher(13L, school, "Dev Menon", false)));

        assertThat(service.getTeachers(1L, false, null, null))
                .extracting(TeacherResponse::isActive).containsExactly(false);
        verify(teacherProfileRepository, never()).findAllBySchoolId(any());
    }

    @Test
    void blankEmployeeNumberIsStoredAsNullAndNotCheckedForDuplicates() {
        when(userService.normalizeOptional("   ")).thenReturn(null);
        when(userService.createUser(any(), any(), any(), any(), any(), any(RoleName.class)))
                .thenReturn(TestData.user(110L, school, "New Teacher", true));
        when(teacherProfileRepository.save(any(TeacherProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateTeacherRequest request = new CreateTeacherRequest();
        request.setFullName("New Teacher");
        request.setEmail("new@example.com");
        request.setPassword("password123");
        request.setEmployeeNumber("   ");

        TeacherResponse response = service.createTeacher(1L, request);

        assertThat(response.getEmployeeNumber()).isNull();
        verify(teacherProfileRepository, never()).existsBySchool_IdAndEmployeeNumber(any(), any());
    }

    @Test
    void duplicateEmployeeNumberInSameSchoolIsRejected() {
        when(userService.normalizeOptional("E1")).thenReturn("E1");
        when(teacherProfileRepository.existsBySchool_IdAndEmployeeNumber(1L, "E1")).thenReturn(true);

        CreateTeacherRequest request = new CreateTeacherRequest();
        request.setFullName("New Teacher");
        request.setEmail("new@example.com");
        request.setPassword("password123");
        request.setEmployeeNumber("E1");

        assertThatThrownBy(() -> service.createTeacher(1L, request))
                .isInstanceOf(DuplicateResourceException.class);
        verify(userService, never()).createUser(any(), any(), any(), any(), any(), any());
    }
}
