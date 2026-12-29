package com.acadsight.backend.integration;

import com.acadsight.backend.dto.ClassTeacherAssignmentResponse;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.InvalidRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AssignmentRulesIntegrationTest extends IntegrationTestBase {

    Long s, section, t1, t2;

    @BeforeEach
    void fixture() {
        s = school("ABC School");
        Long y = year(s, 2026);
        section = section(s, schoolClass(s, "Class 5"), y, "A");
        t1 = teacher(s, "t1@example.com");
        t2 = teacher(s, "t2@example.com");
    }

    @Test
    void classTeacherReassignAndEndKeepHistory() {
        Long first = classTeacherAssignmentService
                .createAssignment(s, classTeacher(t1, section, date(2026, 6, 1), null)).getId();

        Long second = classTeacherAssignmentService
                .reassign(s, first, reassignment(t2, date(2026, 9, 1))).getId();
        classTeacherAssignmentService.endAssignment(s, second, ending(date(2026, 12, 31)));

        assertThat(classTeacherAssignmentService.getHistoryBySection(s, section))
                .extracting(ClassTeacherAssignmentResponse::getTeacherProfileId,
                        ClassTeacherAssignmentResponse::getStartDate,
                        ClassTeacherAssignmentResponse::getEndDate)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(t1, date(2026, 6, 1), date(2026, 8, 31)),
                        org.assertj.core.groups.Tuple.tuple(t2, date(2026, 9, 1), date(2026, 12, 31)));
        assertThat(classTeacherAssignmentService.getBySection(s, section, date(2027, 1, 1))).isEmpty();
    }

    @Test
    void classTeacherRangesAreInclusiveAtBothEnds() {
        classTeacherAssignmentService.createAssignment(
                s, classTeacher(t1, section, date(2026, 6, 1), date(2026, 6, 30)));

        assertThatThrownBy(() -> classTeacherAssignmentService.createAssignment(
                s, classTeacher(t2, section, date(2026, 6, 30), null)))
                .isInstanceOf(DuplicateResourceException.class);

        classTeacherAssignmentService.createAssignment(s, classTeacher(t2, section, date(2026, 7, 1), null));
        assertThat(count("class_teacher_assignments")).isEqualTo(2);
    }

    @Test
    void correctionMayKeepItsOwnDatesButMayNotOverlapAnotherRow() {
        Long first = classTeacherAssignmentService.createAssignment(
                s, classTeacher(t1, section, date(2026, 6, 1), date(2026, 6, 30))).getId();
        classTeacherAssignmentService.createAssignment(s, classTeacher(t2, section, date(2026, 7, 1), null));

        classTeacherAssignmentService.correctAssignment(
                s, first, correction(t2, date(2026, 6, 1), date(2026, 6, 30)));

        assertThatThrownBy(() -> classTeacherAssignmentService.correctAssignment(
                s, first, correction(t2, date(2026, 6, 1), date(2026, 7, 1))))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(classTeacherAssignmentService.getAssignmentById(s, first).getEndDate())
                .isEqualTo(date(2026, 6, 30));
    }

    @Test
    void reassigningToAnInactiveTeacherLeavesTheCurrentRowOpen() {
        Long first = classTeacherAssignmentService
                .createAssignment(s, classTeacher(t1, section, date(2026, 6, 1), null)).getId();
        teacherService.updateActiveStatus(s, t2, false);

        assertThatThrownBy(() -> classTeacherAssignmentService
                .reassign(s, first, reassignment(t2, date(2026, 9, 1))))
                .isInstanceOf(InvalidRequestException.class);

        assertThat(classTeacherAssignmentService.getAssignmentById(s, first).getEndDate()).isNull();
        assertThat(count("class_teacher_assignments")).isEqualTo(1);
    }

    @Test
    void databaseRejectsOverlappingClassTeacherWithoutTheServiceCheck() {
        classTeacherAssignmentService.createAssignment(s, classTeacher(t1, section, date(2026, 6, 1), null));

        assertThatThrownBy(() -> jdbc.update(
                "insert into class_teacher_assignments (teacher_profile_id, class_section_id, start_date) "
                        + "values (?, ?, ?)", t2, section, date(2026, 8, 1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
