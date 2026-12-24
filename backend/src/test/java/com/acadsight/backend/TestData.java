package com.acadsight.backend;

import com.acadsight.backend.entity.*;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;

/** Builds in-memory entities (with ids) for unit tests; nothing is persisted. */
public final class TestData {

    private TestData() {
    }

    public static School school(long id) {
        School school = new School();
        ReflectionTestUtils.setField(school, "id", id);
        school.setName("School " + id);
        return school;
    }

    public static User user(long id, School school, String name, boolean active) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setSchool(school);
        user.setFullName(name);
        user.setEmail(name.toLowerCase().replace(' ', '.') + "@example.com");
        user.setActive(active);
        return user;
    }

    public static TeacherProfile teacher(long id, School school, String name, boolean active) {
        TeacherProfile teacher = new TeacherProfile();
        ReflectionTestUtils.setField(teacher, "id", id);
        teacher.setUser(user(id + 100, school, name, active));
        teacher.setSchool(school);
        return teacher;
    }

    public static StudentProfile student(long id, School school, String name, boolean active) {
        StudentProfile student = new StudentProfile();
        ReflectionTestUtils.setField(student, "id", id);
        student.setUser(user(id + 200, school, name, active));
        student.setSchool(school);
        student.setAdmissionNumber("ADM" + id);
        return student;
    }

    public static AcademicYear year(long id, School school, int startYear) {
        AcademicYear year = new AcademicYear();
        ReflectionTestUtils.setField(year, "id", id);
        ReflectionTestUtils.setField(year, "school", school);
        ReflectionTestUtils.setField(year, "startYear", startYear);
        ReflectionTestUtils.setField(year, "endYear", startYear + 1);
        ReflectionTestUtils.setField(year, "startDate", LocalDate.of(startYear, 6, 1));
        ReflectionTestUtils.setField(year, "endDate", LocalDate.of(startYear + 1, 4, 30));
        return year;
    }

    public static ClassSection section(long id, School school, AcademicYear year, String className, String name) {
        SchoolClass schoolClass = new SchoolClass();
        ReflectionTestUtils.setField(schoolClass, "id", id + 500);
        ReflectionTestUtils.setField(schoolClass, "school", school);
        ReflectionTestUtils.setField(schoolClass, "name", className);

        ClassSection section = new ClassSection();
        ReflectionTestUtils.setField(section, "id", id);
        ReflectionTestUtils.setField(section, "schoolClass", schoolClass);
        ReflectionTestUtils.setField(section, "academicYear", year);
        ReflectionTestUtils.setField(section, "name", name);
        return section;
    }

    public static Subject subject(long id, School school, String name) {
        Subject subject = new Subject();
        ReflectionTestUtils.setField(subject, "id", id);
        ReflectionTestUtils.setField(subject, "school", school);
        ReflectionTestUtils.setField(subject, "name", name);
        return subject;
    }
}
