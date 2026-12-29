package com.acadsight.backend.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AuthorizationHttpTest extends HttpTestBase {

    @Autowired List<RequestMappingHandlerMapping> mappings;

    Long a, b, yearA, sectionA, sectionOther, subjectA, studentA, studentA2, studentB, enrollmentA, enrollmentOther;
    String base;

    @BeforeEach
    void fixture() {
        LocalDate today = LocalDate.now();
        int start = today.getMonthValue() >= 6 ? today.getYear() : today.getYear() - 1;

        a = school("School A");
        b = school("School B");
        admin(a, "admin@a.test");
        admin(b, "admin@b.test");
        yearA = year(a, start);
        academicYearService.setCurrentAcademicYear(a, yearA);
        Long classA = schoolClass(a, "Class 5");
        sectionA = section(a, classA, yearA, "A");
        sectionOther = section(a, classA, yearA, "B");
        subjectA = subject(a, "Maths");
        Long subjectTeacher = teacher(a, "subject@a.test");
        Long classTeacherId = teacher(a, "class@a.test");
        studentA = student(a, "s1@a.test", "A1");
        studentA2 = student(a, "s2@a.test", "A2");
        studentB = student(b, "s1@b.test", "B1");
        enrollmentA = enrollmentService.createEnrollment(a, enrollment(studentA, sectionA, yearA, "1")).getId();
        enrollmentOther = enrollmentService.createEnrollment(a, enrollment(studentA2, sectionOther, yearA, "1")).getId();
        teacherAssignmentService.createAssignment(a,
                subjectAssignment(subjectTeacher, subjectA, sectionA, date(start, 6, 1), null));
        classTeacherAssignmentService.createAssignment(a,
                classTeacher(classTeacherId, sectionA, date(start, 6, 1), null));
        for (String email : List.of("subject@a.test", "class@a.test", "s1@a.test")) {
            activate(email);
        }
        base = "/api/schools/" + a;
    }

    @Test
    void anotherSchoolIsIndistinguishableFromAMissingOne() {
        ApiClient admin = signedIn("admin@a.test");

        HttpResponse<String> other = admin.get("/api/schools/" + b + "/students");
        HttpResponse<String> missing = admin.get("/api/schools/999999/students");
        assertStatus(other, 404);
        assertStatus(missing, 404);
        assertThat(JsonPath.<String>read(other.body(), "$.title"))
                .isEqualTo(JsonPath.<String>read(missing.body(), "$.title"));

        // another school's ids inside my own school path
        assertStatus(admin.get(base + "/students/" + studentB), 404);
        assertStatus(admin.put("/api/schools/" + b, "{\"name\":\"Taken\",\"address\":\"x\"}"), 404);
        assertStatus(admin.post("/api/schools/" + b + "/subjects", "{\"name\":\"Planted\"}"), 404);
        assertThat(jdbc.queryForObject("select name from schools where id = ?", String.class, b))
                .isEqualTo("School B");

        List<Integer> visible = JsonPath.read(admin.get("/api/schools").body(), "$[*].id");
        assertThat(visible).containsExactly(a.intValue());
    }

    @Test
    void schoolsCannotBeCreatedOverHttp() {
        assertStatus(signedIn("admin@a.test").post("/api/schools", "{\"name\":\"X\",\"address\":\"y\"}"), 405);
        assertThat(count("schools")).isEqualTo(2);
    }

    @Test
    void studentSeesOnlyTheirOwnRecords() {
        ApiClient student = signedIn("s1@a.test");

        assertStatus(student.get(base + "/students/" + studentA), 200);
        assertStatus(student.get(base + "/students/" + studentA + "/enrollments"), 200);
        assertStatus(student.get(base + "/enrollments/" + enrollmentA), 200);
        assertStatus(student.get(base + "/students/" + studentA2), 403);
        assertStatus(student.get(base + "/students/" + studentA2 + "/enrollments"), 403);
        assertStatus(student.get(base + "/enrollments/" + enrollmentOther), 403);
        assertStatus(student.get(base + "/students"), 403);
        assertStatus(student.get(base + "/subjects"), 403);
        assertStatus(student.get(base + "/sections/" + sectionA + "/enrollments"), 403);
        assertStatus(student.post(base + "/subjects", "{\"name\":\"Hacking\"}"), 403);
    }

    @Test
    void subjectTeacherGetsAMinimalRosterOfTheirOwnSectionsOnly() {
        ApiClient teacher = signedIn("subject@a.test");

        HttpResponse<String> roster = teacher.get(base + "/sections/" + sectionA + "/enrollments");
        assertStatus(roster, 200);
        assertThat(roster.body()).doesNotContain("A1");
        assertThat(JsonPath.<List<Object>>read(roster.body(), "$")).hasSize(1);
        assertStatus(teacher.get(base + "/sections/" + sectionOther + "/enrollments"), 403);
        assertStatus(teacher.get(base + "/students/" + studentA), 403);
        assertStatus(teacher.get(base + "/students"), 403);
        assertStatus(teacher.put(base + "/enrollments/" + enrollmentA + "/status",
                "{\"status\":\"COMPLETED\"}"), 403);
    }

    @Test
    void classTeacherSeesFullerProfilesOfTheirClass() {
        ApiClient teacher = signedIn("class@a.test");

        HttpResponse<String> profile = teacher.get(base + "/students/" + studentA);
        assertStatus(profile, 200);
        assertThat(JsonPath.<Object>read(profile.body(), "$.userId")).isNull();
        assertThat(teacher.get(base + "/sections/" + sectionA + "/enrollments").body()).contains("A1");
        assertStatus(teacher.get(base + "/students/" + studentA2), 403);
    }

    @Test
    void everySchoolRouteNamesItsSchoolAndDeclaresARule() {
        int[] checked = {0};
        mappings.forEach(mapping -> mapping.getHandlerMethods().forEach((info, method) ->
                info.getPatternValues().stream()
                        .filter(path -> path.startsWith("/api/schools"))
                        .forEach(path -> {
                            checked[0]++;
                            if (!path.equals("/api/schools")) {
                                assertThat(path).startsWith("/api/schools/{schoolId}");
                            }
                            assertThat(method.hasMethodAnnotation(PreAuthorize.class)).as(path).isTrue();
                        })));
        assertThat(checked[0]).isGreaterThan(40);
    }
}
