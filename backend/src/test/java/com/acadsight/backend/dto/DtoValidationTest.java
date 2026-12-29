package com.acadsight.backend.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class DtoValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private Set<String> invalidFields(Object dto) {
        return validator.validate(dto).stream()
                .map(ConstraintViolation::getPropertyPath).map(Object::toString)
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void teacherRequestRequiresNameEmailAndPasswordOfSaneLength() {
        CreateTeacherRequest r = new CreateTeacherRequest();
        assertThat(invalidFields(r)).contains("fullName", "email", "password");

        r.setFullName("Asha Rao");
        r.setEmail("not-an-email");
        r.setPassword("short");
        assertThat(invalidFields(r)).containsExactlyInAnyOrder("email", "password");

        r.setEmail("asha@example.com");
        r.setPassword("a".repeat(129));
        assertThat(invalidFields(r)).containsExactly("password");

        r.setPassword("longenough");
        assertThat(invalidFields(r)).isEmpty();
    }

    @Test
    void employeeNumberIsLimitedToColumnLength() {
        CreateTeacherRequest r = new CreateTeacherRequest();
        r.setFullName("Asha Rao");
        r.setEmail("asha@example.com");
        r.setPassword("longenough");
        r.setEmployeeNumber("E".repeat(51));
        assertThat(invalidFields(r)).containsExactly("employeeNumber");
    }

    @Test
    void sectionAndClassNamesMatchColumnLimits() {
        CreateSchoolClassRequest c = new CreateSchoolClassRequest();
        c.setName("x".repeat(51));
        assertThat(invalidFields(c)).containsExactly("name");

        CreateClassSectionRequest s = new CreateClassSectionRequest();
        s.setName("x".repeat(21));
        s.setAcademicYearId(1L);
        assertThat(invalidFields(s)).containsExactly("name");
    }

    @Test
    void assignmentRequestsRequireStartDate() {
        CreateTeacherAssignmentRequest r = new CreateTeacherAssignmentRequest();
        r.setTeacherProfileId(1L);
        r.setSubjectId(1L);
        r.setClassSectionId(1L);
        assertThat(invalidFields(r)).containsExactly("startDate");
        r.setStartDate(LocalDate.of(2026, 6, 1));
        assertThat(invalidFields(r)).isEmpty();
    }

    @Test
    void statusRequestsRequireValue() {
        assertThat(invalidFields(new UpdateActiveStatusRequest())).containsExactly("active");
        assertThat(invalidFields(new UpdateEnrollmentStatusRequest())).containsExactly("status");
        assertThat(invalidFields(new EndAssignmentRequest())).containsExactly("endDate");
    }
}
