package com.acadsight.backend.integration;

import com.acadsight.backend.dto.*;
import com.acadsight.backend.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;

/**
 * Shared setup for tests against the real PostgreSQL test database (acadsight_test).
 * Fixtures are created through the real services.
 */
@SpringBootTest
abstract class IntegrationTestBase {

    @Autowired JdbcTemplate jdbc;
    @Autowired SchoolService schoolService;
    @Autowired AcademicYearService academicYearService;
    @Autowired SchoolClassService schoolClassService;
    @Autowired ClassSectionService classSectionService;
    @Autowired SubjectService subjectService;
    @Autowired TeacherService teacherService;
    @Autowired StudentService studentService;
    @Autowired TeacherAssignmentService teacherAssignmentService;
    @Autowired ClassTeacherAssignmentService classTeacherAssignmentService;
    @Autowired StudentEnrollmentService enrollmentService;

    @BeforeEach
    void cleanDatabase() {
        // roles are seeded by Flyway and must survive
        jdbc.execute("""
                TRUNCATE TABLE spring_session, account_audit, enrollment_section_transfers, class_teacher_assignments, teacher_assignments, student_enrollments,
                    student_profiles, teacher_profiles, user_roles, users, class_sections, subjects,
                    school_classes, academic_years, schools RESTART IDENTITY CASCADE""");
    }

    static LocalDate date(int year, int month, int day) {
        return LocalDate.of(year, month, day);
    }

    int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    Long school(String name) {
        CreateSchoolRequest r = new CreateSchoolRequest();
        r.setName(name);
        r.setAddress("Madurai");
        return schoolService.createSchool(r).getId();
    }

    CreateAcademicYearRequest yearRequest(int startYear, int endYear, LocalDate start, LocalDate end) {
        CreateAcademicYearRequest r = new CreateAcademicYearRequest();
        r.setStartYear(startYear);
        r.setEndYear(endYear);
        r.setStartDate(start);
        r.setEndDate(end);
        return r;
    }

    Long year(Long schoolId, int startYear) {
        return academicYearService.createAcademicYear(schoolId, yearRequest(
                startYear, startYear + 1, date(startYear, 6, 1), date(startYear + 1, 4, 30))).getId();
    }

    Long schoolClass(Long schoolId, String name) {
        CreateSchoolClassRequest r = new CreateSchoolClassRequest();
        r.setName(name);
        return schoolClassService.createSchoolClass(schoolId, r).getId();
    }

    Long section(Long schoolId, Long classId, Long yearId, String name) {
        CreateClassSectionRequest r = new CreateClassSectionRequest();
        r.setAcademicYearId(yearId);
        r.setName(name);
        return classSectionService.createClassSection(schoolId, classId, r).getId();
    }

    Long subject(Long schoolId, String name) {
        CreateSubjectRequest r = new CreateSubjectRequest();
        r.setName(name);
        return subjectService.createSubject(schoolId, r).getId();
    }

    Long teacher(Long schoolId, String email) {
        CreateTeacherRequest r = new CreateTeacherRequest();
        r.setFullName("Teacher " + email);
        r.setEmail(email);
        r.setPassword("password123");
        return teacherService.createTeacher(schoolId, r).getTeacherProfileId();
    }

    Long student(Long schoolId, String email, String admissionNumber) {
        CreateStudentRequest r = new CreateStudentRequest();
        r.setFullName("Student " + email);
        r.setEmail(email);
        r.setPassword("password123");
        r.setAdmissionNumber(admissionNumber);
        return studentService.createStudent(schoolId, r).getStudentProfileId();
    }

    CreateStudentEnrollmentRequest enrollment(Long studentId, Long sectionId, Long yearId, String roll) {
        CreateStudentEnrollmentRequest r = new CreateStudentEnrollmentRequest();
        r.setStudentProfileId(studentId);
        r.setClassSectionId(sectionId);
        r.setAcademicYearId(yearId);
        r.setRollNumber(roll);
        return r;
    }

    CreateTeacherAssignmentRequest subjectAssignment(
            Long teacherId, Long subjectId, Long sectionId, LocalDate start, LocalDate end) {
        CreateTeacherAssignmentRequest r = new CreateTeacherAssignmentRequest();
        r.setTeacherProfileId(teacherId);
        r.setSubjectId(subjectId);
        r.setClassSectionId(sectionId);
        r.setStartDate(start);
        r.setEndDate(end);
        return r;
    }

    CreateClassTeacherAssignmentRequest classTeacher(
            Long teacherId, Long sectionId, LocalDate start, LocalDate end) {
        CreateClassTeacherAssignmentRequest r = new CreateClassTeacherAssignmentRequest();
        r.setTeacherProfileId(teacherId);
        r.setClassSectionId(sectionId);
        r.setStartDate(start);
        r.setEndDate(end);
        return r;
    }

    ReassignAssignmentRequest reassignment(Long teacherId, LocalDate start) {
        ReassignAssignmentRequest r = new ReassignAssignmentRequest();
        r.setTeacherProfileId(teacherId);
        r.setStartDate(start);
        return r;
    }

    EndAssignmentRequest ending(LocalDate end) {
        EndAssignmentRequest r = new EndAssignmentRequest();
        r.setEndDate(end);
        return r;
    }

    CorrectAssignmentRequest correction(Long teacherId, LocalDate start, LocalDate end) {
        CorrectAssignmentRequest r = new CorrectAssignmentRequest();
        r.setTeacherProfileId(teacherId);
        r.setStartDate(start);
        r.setEndDate(end);
        return r;
    }

    TransferEnrollmentRequest transfer(Long sectionId, String roll) {
        TransferEnrollmentRequest r = new TransferEnrollmentRequest();
        r.setClassSectionId(sectionId);
        r.setRollNumber(roll);
        return r;
    }

    UpdateEnrollmentStatusRequest statusChange(com.acadsight.backend.entity.EnrollmentStatus value) {
        UpdateEnrollmentStatusRequest r = new UpdateEnrollmentStatusRequest();
        r.setStatus(value);
        return r;
    }
}
