package com.acadsight.backend.integration;

import com.acadsight.backend.dto.StudentEnrollmentResponse;
import com.acadsight.backend.entity.EnrollmentStatus;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Promotion with the existing model (a new enrollment per year), academic years and name scopes. */
class AcademicHistoryIntegrationTest extends IntegrationTestBase {

    @Test
    void promotionAndRepeatCreateNewRowsAndLeaveTheOldOnesAlone() {
        Long s = school("ABC School");
        Long y1 = year(s, 2026);
        Long y2 = year(s, 2027);
        Long class5 = schoolClass(s, "Class 5");
        Long class6 = schoolClass(s, "Class 6");
        Long fiveA = section(s, class5, y1, "A");
        Long sixB = section(s, class6, y2, "B");
        Long fiveAagain = section(s, class5, y2, "A");
        Long charu = student(s, "charu@example.com", "A1");
        Long ravi = student(s, "ravi@example.com", "A2");

        StudentEnrollmentResponse old = enrollmentService.createEnrollment(s, enrollment(charu, fiveA, y1, "1"));
        enrollmentService.updateStatus(s, old.getId(), statusChange(EnrollmentStatus.COMPLETED));
        enrollmentService.createEnrollment(s, enrollment(charu, sixB, y2, "7"));
        enrollmentService.createEnrollment(s, enrollment(ravi, fiveA, y1, "2"));
        enrollmentService.createEnrollment(s, enrollment(ravi, fiveAagain, y2, "2"));

        assertThat(enrollmentService.getEnrollmentsByStudent(s, charu))
                .extracting(StudentEnrollmentResponse::getSchoolClassName,
                        StudentEnrollmentResponse::getRollNumber, StudentEnrollmentResponse::getStatus)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Class 6", "7", EnrollmentStatus.ACTIVE),
                        org.assertj.core.groups.Tuple.tuple("Class 5", "1", EnrollmentStatus.COMPLETED));
        assertThat(enrollmentService.getEnrollmentsByStudent(s, ravi))
                .extracting(StudentEnrollmentResponse::getSchoolClassName)
                .containsExactly("Class 5", "Class 5");
    }

    @Test
    void rollNumbersAreScopedToOneSectionAndAFailedTransferChangesNothing() {
        Long s = school("ABC School");
        Long y = year(s, 2026);
        Long classId = schoolClass(s, "Class 5");
        Long a = section(s, classId, y, "A");
        Long b = section(s, classId, y, "B");
        Long st1 = student(s, "s1@example.com", "A1");
        Long st2 = student(s, "s2@example.com", "A2");
        Long st3 = student(s, "s3@example.com", "A3");

        Long first = enrollmentService.createEnrollment(s, enrollment(st1, a, y, "1")).getId();
        enrollmentService.createEnrollment(s, enrollment(st2, b, y, "1"));
        assertThatThrownBy(() -> enrollmentService.createEnrollment(s, enrollment(st3, a, y, " 1 ")))
                .isInstanceOf(DuplicateResourceException.class);
        assertThatThrownBy(() -> enrollmentService.transferSection(s, first, transfer(b, "1")))
                .isInstanceOf(DuplicateResourceException.class);

        assertThat(enrollmentService.getEnrollmentById(s, first).getClassSectionId()).isEqualTo(a);
    }

    @Test
    void academicYearRulesAndCurrentYearSelection() {
        Long s = school("ABC School");
        Long first = year(s, 2026);
        Long second = year(s, 2027);

        assertThat(academicYearService.getCurrentAcademicYear(s).getId()).isEqualTo(first);
        academicYearService.setCurrentAcademicYear(s, second);
        assertThat(academicYearService.getCurrentAcademicYear(s).getId()).isEqualTo(second);

        assertThatThrownBy(() -> year(s, 2026)).isInstanceOf(DuplicateResourceException.class);
        assertThatThrownBy(() -> academicYearService.createAcademicYear(s,
                yearRequest(2030, 2032, date(2030, 6, 1), date(2032, 4, 30))))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> academicYearService.createAcademicYear(s,
                yearRequest(2030, 2031, date(2031, 4, 30), date(2030, 6, 1))))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> academicYearService.createAcademicYear(s,
                yearRequest(2030, 2031, date(2029, 6, 1), date(2031, 4, 30))))
                .isInstanceOf(InvalidRequestException.class);
        assertThat(count("academic_years")).isEqualTo(2);
    }

    @Test
    void classSectionSubjectAndEmailUniquenessScopes() {
        Long s1 = school("School One");
        Long s2 = school("School Two");
        Long y = year(s1, 2026);
        Long classId = schoolClass(s1, "Class 5");
        section(s1, classId, y, "A");
        subject(s1, "Maths");
        schoolClass(s2, "Class 5");
        subject(s2, "Maths");
        teacher(s1, "same@example.com");

        assertThatThrownBy(() -> schoolClass(s1, " Class 5 ")).isInstanceOf(DuplicateResourceException.class);
        assertThatThrownBy(() -> section(s1, classId, y, "A")).isInstanceOf(DuplicateResourceException.class);
        assertThatThrownBy(() -> subject(s1, "Maths")).isInstanceOf(DuplicateResourceException.class);
        // email is the login name, so it is unique across schools and ignores case
        assertThatThrownBy(() -> teacher(s2, "SAME@example.com")).isInstanceOf(DuplicateResourceException.class);
    }
}
