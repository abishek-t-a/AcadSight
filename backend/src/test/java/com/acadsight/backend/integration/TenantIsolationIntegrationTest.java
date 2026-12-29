package com.acadsight.backend.integration;

import com.acadsight.backend.dto.UpdateStudentRequest;
import com.acadsight.backend.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Service-level ownership checks between two schools. This does NOT prove tenant
 * isolation over HTTP: until authentication exists, the caller chooses the school id.
 */
class TenantIsolationIntegrationTest extends IntegrationTestBase {

    Long s1, s2;
    Long year1, class1, section1, subject1, teacher1, student1;
    Long year2, class2, section2, subject2, teacher2, student2;

    @BeforeEach
    void fixture() {
        s1 = school("School One");
        year1 = year(s1, 2026);
        class1 = schoolClass(s1, "Class 5");
        section1 = section(s1, class1, year1, "A");
        subject1 = subject(s1, "Maths");
        teacher1 = teacher(s1, "t1@example.com");
        student1 = student(s1, "s1@example.com", "A1");

        s2 = school("School Two");
        year2 = year(s2, 2026);
        class2 = schoolClass(s2, "Class 5");
        section2 = section(s2, class2, year2, "A");
        subject2 = subject(s2, "Maths");
        teacher2 = teacher(s2, "t2@example.com");
        student2 = student(s2, "s2@example.com", "A1");
    }

    private void assertNotFound(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void assignmentsRejectEveryForeignReference() {
        var start = date(2026, 6, 1);
        assertNotFound(() -> teacherAssignmentService.createAssignment(
                s1, subjectAssignment(teacher2, subject1, section1, start, null)));
        assertNotFound(() -> teacherAssignmentService.createAssignment(
                s1, subjectAssignment(teacher1, subject2, section1, start, null)));
        assertNotFound(() -> teacherAssignmentService.createAssignment(
                s1, subjectAssignment(teacher1, subject1, section2, start, null)));
        assertNotFound(() -> classTeacherAssignmentService.createAssignment(
                s1, classTeacher(teacher2, section1, start, null)));
        assertNotFound(() -> classTeacherAssignmentService.createAssignment(
                s1, classTeacher(teacher1, section2, start, null)));

        assertThat(count("teacher_assignments")).isZero();
        assertThat(count("class_teacher_assignments")).isZero();
    }

    @Test
    void anotherSchoolCannotEndReassignOrCorrectAssignments() {
        Long subjectRow = teacherAssignmentService.createAssignment(
                s1, subjectAssignment(teacher1, subject1, section1, date(2026, 6, 1), null)).getId();
        Long classRow = classTeacherAssignmentService.createAssignment(
                s1, classTeacher(teacher1, section1, date(2026, 6, 1), null)).getId();

        assertNotFound(() -> teacherAssignmentService.endAssignment(s2, subjectRow, ending(date(2026, 7, 1))));
        assertNotFound(() -> teacherAssignmentService.reassign(s2, subjectRow, reassignment(teacher2, date(2026, 7, 1))));
        assertNotFound(() -> teacherAssignmentService.correctAssignment(
                s2, subjectRow, correction(teacher2, date(2026, 6, 1), null)));
        assertNotFound(() -> classTeacherAssignmentService.endAssignment(s2, classRow, ending(date(2026, 7, 1))));
        assertNotFound(() -> classTeacherAssignmentService.reassign(s2, classRow, reassignment(teacher2, date(2026, 7, 1))));
        assertNotFound(() -> classTeacherAssignmentService.correctAssignment(
                s2, classRow, correction(teacher2, date(2026, 6, 1), null)));

        assertThat(teacherAssignmentService.getAssignmentById(s1, subjectRow).getEndDate()).isNull();
        assertThat(classTeacherAssignmentService.getAssignmentById(s1, classRow).getTeacherProfileId())
                .isEqualTo(teacher1);
    }

    @Test
    void enrollmentsCannotCrossSchools() {
        assertNotFound(() -> enrollmentService.createEnrollment(s1, enrollment(student2, section1, year1, "1")));
        assertNotFound(() -> enrollmentService.createEnrollment(s1, enrollment(student1, section2, year2, "1")));

        Long id = enrollmentService.createEnrollment(s1, enrollment(student1, section1, year1, "1")).getId();
        assertNotFound(() -> enrollmentService.transferSection(s1, id, transfer(section2, "2")));
        assertNotFound(() -> enrollmentService.transferSection(s2, id, transfer(section2, "2")));
        assertNotFound(() -> enrollmentService.updateStatus(
                s2, id, statusChange(com.acadsight.backend.entity.EnrollmentStatus.WITHDRAWN)));
        assertNotFound(() -> enrollmentService.getEnrollmentById(s2, id));
        assertNotFound(() -> enrollmentService.getEnrollmentsByStudent(s2, student1));

        assertThat(enrollmentService.getEnrollmentById(s1, id).getClassSectionId()).isEqualTo(section1);
    }

    @Test
    void structureAndPeopleOfAnotherSchoolCannotBeReadOrChanged() {
        assertNotFound(() -> section(s1, class2, year1, "B"));
        assertNotFound(() -> section(s1, class1, year2, "B"));
        assertNotFound(() -> schoolClassService.getSchoolClassById(s1, class2));
        assertNotFound(() -> classSectionService.getSectionById(s1, class2, section2));
        assertNotFound(() -> subjectService.getSubjectById(s1, subject2));
        assertNotFound(() -> academicYearService.getAcademicYearById(s1, year2));
        assertNotFound(() -> academicYearService.setCurrentAcademicYear(s1, year2));
        assertNotFound(() -> teacherService.updateActiveStatus(s1, teacher2, false));
        assertNotFound(() -> studentService.updateActiveStatus(s1, student2, false));

        UpdateStudentRequest update = new UpdateStudentRequest();
        update.setFullName("Changed");
        update.setEmail("changed@example.com");
        update.setAdmissionNumber("Z9");
        assertNotFound(() -> studentService.updateStudent(s1, student2, update));

        assertThat(studentService.getStudentById(s2, student2).isActive()).isTrue();
        assertThat(studentService.getStudentById(s2, student2).getEmail()).isEqualTo("s2@example.com");
        assertThat(academicYearService.getCurrentAcademicYear(s1).getId()).isEqualTo(year1);
    }

    @Test
    void databaseRejectsAProfileWhoseSchoolDiffersFromItsUsers() {
        assertThatThrownBy(() -> jdbc.update(
                "update student_profiles set school_id = ?, admission_number = 'Z1' where id = ?", s2, student1))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "update teacher_profiles set school_id = ? where id = ?", s2, teacher1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
