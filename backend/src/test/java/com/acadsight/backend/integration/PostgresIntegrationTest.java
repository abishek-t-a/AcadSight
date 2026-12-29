package com.acadsight.backend.integration;

import com.acadsight.backend.dto.*;
import com.acadsight.backend.entity.EnrollmentStatus;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs against the real PostgreSQL test database (acadsight_test). The schema comes
 * from Flyway and Hibernate runs with ddl-auto=validate, so merely loading this
 * context proves the entities match the migrations.
 */
@SpringBootTest
class PostgresIntegrationTest {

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
                TRUNCATE TABLE class_teacher_assignments, teacher_assignments, student_enrollments,
                    student_profiles, teacher_profiles, user_roles, users, class_sections, subjects,
                    school_classes, academic_years, schools RESTART IDENTITY CASCADE""");
    }

    private Long school(String name) {
        CreateSchoolRequest r = new CreateSchoolRequest();
        r.setName(name);
        r.setAddress("Madurai");
        r.setContactEmail(name.toLowerCase().replace(" ", "") + "@example.com");
        r.setPhone("9876543210");
        return schoolService.createSchool(r).getId();
    }

    private Long year(Long schoolId, int startYear) {
        CreateAcademicYearRequest r = new CreateAcademicYearRequest();
        r.setStartYear(startYear);
        r.setEndYear(startYear + 1);
        r.setStartDate(LocalDate.of(startYear, 6, 1));
        r.setEndDate(LocalDate.of(startYear + 1, 4, 30));
        return academicYearService.createAcademicYear(schoolId, r).getId();
    }

    private Long section(Long schoolId, Long yearId, String className, String name) {
        CreateSchoolClassRequest c = new CreateSchoolClassRequest();
        c.setName(className);
        Long classId = schoolClassService.createSchoolClass(schoolId, c).getId();
        CreateClassSectionRequest s = new CreateClassSectionRequest();
        s.setAcademicYearId(yearId);
        s.setName(name);
        return classSectionService.createClassSection(schoolId, classId, s).getId();
    }

    private Long sectionInClass(Long schoolId, Long classId, Long yearId, String name) {
        CreateClassSectionRequest s = new CreateClassSectionRequest();
        s.setAcademicYearId(yearId);
        s.setName(name);
        return classSectionService.createClassSection(schoolId, classId, s).getId();
    }

    private Long subject(Long schoolId, String name) {
        CreateSubjectRequest r = new CreateSubjectRequest();
        r.setName(name);
        return subjectService.createSubject(schoolId, r).getId();
    }

    private Long teacher(Long schoolId, String email, String employeeNumber) {
        CreateTeacherRequest r = new CreateTeacherRequest();
        r.setFullName("Teacher " + email);
        r.setEmail(email);
        r.setPassword("password123");
        r.setEmployeeNumber(employeeNumber);
        return teacherService.createTeacher(schoolId, r).getTeacherProfileId();
    }

    private Long student(Long schoolId, String email, String admission) {
        CreateStudentRequest r = new CreateStudentRequest();
        r.setFullName("Student " + email);
        r.setEmail(email);
        r.setPassword("password123");
        r.setAdmissionNumber(admission);
        return studentService.createStudent(schoolId, r).getStudentProfileId();
    }

    private CreateTeacherAssignmentRequest assign(Long teacher, Long subject, Long section, LocalDate start, LocalDate end) {
        CreateTeacherAssignmentRequest r = new CreateTeacherAssignmentRequest();
        r.setTeacherProfileId(teacher);
        r.setSubjectId(subject);
        r.setClassSectionId(section);
        r.setStartDate(start);
        r.setEndDate(end);
        return r;
    }

    @Test
    void rolesAreSeededAndPasswordIsHashed() {
        Long s = school("ABC School");
        teacher(s, "Asha@Example.com", null);

        assertThat(jdbc.queryForList("select name from roles order by name", String.class))
                .containsExactly("ADMIN", "STUDENT", "TEACHER");
        assertThat(jdbc.queryForObject("select email from users", String.class)).isEqualTo("asha@example.com");
        assertThat(jdbc.queryForObject("select password_hash from users", String.class)).startsWith("{pbkdf2-v1}");
    }

    @Test
    void employeeAndAdmissionNumbersAreUniquePerSchoolNotGlobally() {
        Long s1 = school("School One");
        Long s2 = school("School Two");

        teacher(s1, "t1@example.com", "E1");
        teacher(s2, "t2@example.com", "E1");               // same number, other school: fine
        assertThatThrownBy(() -> teacher(s1, "t3@example.com", "E1"))
                .isInstanceOf(DuplicateResourceException.class);

        teacher(s1, "t4@example.com", " ");                // blank -> null, may repeat
        teacher(s1, "t5@example.com", null);
        assertThat(jdbc.queryForObject(
                "select count(*) from teacher_profiles where employee_number is null", Integer.class)).isEqualTo(2);

        student(s1, "s1@example.com", "A1");
        student(s2, "s2@example.com", "A1");
        assertThatThrownBy(() -> student(s1, "s3@example.com", "A1"))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void assignmentHistoryOverlapAndAsOfLookups() {
        Long s = school("ABC School");
        Long y = year(s, 2026);
        Long sec = section(s, y, "Class 5", "A");
        Long maths = subject(s, "Maths");
        Long t1 = teacher(s, "t1@example.com", "E1");
        Long t2 = teacher(s, "t2@example.com", "E2");

        TeacherAssignmentResponse first = teacherAssignmentService.createAssignment(
                s, assign(t1, maths, sec, LocalDate.of(2026, 6, 1), null));
        // a second open assignment for the same subject+section overlaps
        assertThatThrownBy(() -> teacherAssignmentService.createAssignment(
                s, assign(t2, maths, sec, LocalDate.of(2026, 7, 1), null)))
                .isInstanceOf(DuplicateResourceException.class);

        ReassignAssignmentRequest re = new ReassignAssignmentRequest();
        re.setTeacherProfileId(t2);
        re.setStartDate(LocalDate.of(2026, 9, 1));
        TeacherAssignmentResponse second = teacherAssignmentService.reassign(s, first.getId(), re);

        assertThat(second.getEndDate()).isNull();
        assertThat(teacherAssignmentService.getAssignmentById(s, first.getId()).getEndDate())
                .isEqualTo(LocalDate.of(2026, 8, 31));
        assertThat(teacherAssignmentService.getHistoryBySection(s, sec, null)).hasSize(2);
        assertThat(teacherAssignmentService.getBySection(s, sec, null, LocalDate.of(2026, 8, 31)))
                .extracting(TeacherAssignmentResponse::getTeacherProfileId).containsExactly(t1);
        assertThat(teacherAssignmentService.getBySection(s, sec, maths, LocalDate.of(2026, 9, 1)))
                .extracting(TeacherAssignmentResponse::getTeacherProfileId).containsExactly(t2);

        // t1's closed period and t2's period do not make either teacher "unassigned" incorrectly
        assertThat(teacherService.getTeachers(s, null, true, LocalDate.of(2026, 9, 1)))
                .extracting(TeacherResponse::getTeacherProfileId).containsExactly(t1);
    }

    @Test
    void databaseExclusionConstraintRejectsOverlapEvenWithoutServiceCheck() {
        Long s = school("ABC School");
        Long y = year(s, 2026);
        Long sec = section(s, y, "Class 5", "A");
        Long maths = subject(s, "Maths");
        Long t1 = teacher(s, "t1@example.com", "E1");

        teacherAssignmentService.createAssignment(s, assign(t1, maths, sec, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30)));

        assertThatThrownBy(() -> jdbc.update(
                "insert into teacher_assignments (teacher_profile_id, subject_id, class_section_id, start_date, end_date) "
                        + "values (?, ?, ?, ?, ?)", t1, maths, sec, LocalDate.of(2026, 6, 30), null))
                .isInstanceOf(DataIntegrityViolationException.class);
        // adjacent (next day) is allowed
        jdbc.update("insert into teacher_assignments (teacher_profile_id, subject_id, class_section_id, start_date, end_date) "
                + "values (?, ?, ?, ?, ?)", t1, maths, sec, LocalDate.of(2026, 7, 1), null);
    }

    @Test
    void inactiveTeacherCannotBeAssignedButHistoryIsKept() {
        Long s = school("ABC School");
        Long y = year(s, 2026);
        Long sec = section(s, y, "Class 5", "A");
        Long maths = subject(s, "Maths");
        Long t1 = teacher(s, "t1@example.com", "E1");

        CreateClassTeacherAssignmentRequest cr = new CreateClassTeacherAssignmentRequest();
        cr.setTeacherProfileId(t1);
        cr.setClassSectionId(sec);
        cr.setStartDate(LocalDate.of(2026, 6, 1));
        classTeacherAssignmentService.createAssignment(s, cr);

        teacherService.updateActiveStatus(s, t1, false);

        assertThatThrownBy(() -> teacherAssignmentService.createAssignment(
                s, assign(t1, maths, sec, LocalDate.of(2026, 6, 1), null)))
                .hasMessageContaining("inactive");
        assertThat(classTeacherAssignmentService.getHistoryBySection(s, sec)).hasSize(1);
        assertThat(teacherService.getTeachers(s, true, null, null)).isEmpty();
        assertThat(teacherService.getTeachers(s, false, null, null)).hasSize(1);
    }

    @Test
    void crossSchoolAccessIsIndistinguishableFromMissing() {
        Long s1 = school("School One");
        Long s2 = school("School Two");
        Long y1 = year(s1, 2026);
        Long sec1 = section(s1, y1, "Class 5", "A");
        Long t1 = teacher(s1, "t1@example.com", "E1");
        Long st1 = student(s1, "s1@example.com", "A1");

        assertThatThrownBy(() -> teacherService.getTeacherById(s2, t1)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> studentService.getStudentById(s2, st1)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> enrollmentService.getEnrollmentsBySection(s2, sec1, null))
                .isInstanceOf(ResourceNotFoundException.class);

        CreateStudentEnrollmentRequest r = new CreateStudentEnrollmentRequest();
        r.setStudentProfileId(st1);
        r.setClassSectionId(sec1);
        r.setAcademicYearId(y1);
        r.setRollNumber("1");
        assertThatThrownBy(() -> enrollmentService.createEnrollment(s2, r)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void enrollmentLifecycleAndRosterOrder() {
        Long s = school("ABC School");
        Long y = year(s, 2026);
        CreateSchoolClassRequest c = new CreateSchoolClassRequest();
        c.setName("Class 5");
        Long classId = schoolClassService.createSchoolClass(s, c).getId();

        Long secA = sectionInClass(s, classId, y, "A");
        Long secB = sectionInClass(s, classId, y, "B");
        Long st1 = student(s, "s1@example.com", "A1");
        Long st2 = student(s, "s2@example.com", "A2");

        StudentEnrollmentResponse e10 = enroll(s, st1, secA, y, "10");
        enroll(s, st2, secA, y, "2");

        assertThat(enrollmentService.getEnrollmentsBySection(s, secA, null))
                .extracting(StudentEnrollmentResponse::getRollNumber).containsExactly("2", "10");

        assertThatThrownBy(() -> enroll(s, st1, secB, y, "1")).isInstanceOf(DuplicateResourceException.class);

        TransferEnrollmentRequest t = new TransferEnrollmentRequest();
        t.setClassSectionId(secB);
        t.setRollNumber("1");
        assertThat(enrollmentService.transferSection(s, e10.getId(), t).getSectionName()).isEqualTo("B");

        UpdateEnrollmentStatusRequest w = new UpdateEnrollmentStatusRequest();
        w.setStatus(EnrollmentStatus.WITHDRAWN);
        enrollmentService.updateStatus(s, e10.getId(), w);
        assertThat(enrollmentService.getEnrollmentsBySection(s, secB, EnrollmentStatus.ACTIVE)).isEmpty();
        assertThat(enrollmentService.getEnrollmentsByStudent(s, st1)).hasSize(1);
    }

    @Test
    void databaseRejectsEnrollmentWhoseYearDiffersFromSectionYear() {
        Long s = school("ABC School");
        Long y1 = year(s, 2026);
        Long y2 = year(s, 2027);
        Long sec = section(s, y1, "Class 5", "A");
        Long st = student(s, "s1@example.com", "A1");

        assertThatThrownBy(() -> jdbc.update(
                "insert into student_enrollments (student_profile_id, class_section_id, academic_year_id, roll_number, enrolled_at, status) "
                        + "values (?, ?, ?, '1', now(), 'ACTIVE')", st, sec, y2))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void schoolCurrentYearMustBelongToThatSchool() {
        Long s1 = school("School One");
        Long s2 = school("School Two");
        Long foreignYear = year(s2, 2026);

        assertThatThrownBy(() -> jdbc.update(
                "update schools set current_academic_year_id = ? where id = ?", foreignYear, s1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private StudentEnrollmentResponse enroll(Long s, Long student, Long section, Long year, String roll) {
        CreateStudentEnrollmentRequest r = new CreateStudentEnrollmentRequest();
        r.setStudentProfileId(student);
        r.setClassSectionId(section);
        r.setAcademicYearId(year);
        r.setRollNumber(roll);
        return enrollmentService.createEnrollment(s, r);
    }
}
