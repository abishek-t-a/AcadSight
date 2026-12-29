package com.acadsight.backend.integration;

import com.acadsight.backend.dto.PromoteStudentsRequest;
import com.acadsight.backend.entity.StudentEnrollment;
import com.acadsight.backend.entity.User;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.InvalidRequestException;
import com.acadsight.backend.repository.StudentEnrollmentRepository;
import com.acadsight.backend.repository.UserRepository;
import com.acadsight.backend.service.PromotionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PromotionAndHistoryIntegrationTest extends IntegrationTestBase {

    @Autowired PromotionService promotionService;
    @Autowired StudentEnrollmentRepository enrollmentRepository;
    @Autowired UserRepository userRepository;

    Long s, year1, year2, five, six, fiveA, fiveB, sixA, repeatA, student1, student2, first, second;

    @BeforeEach
    void fixture() {
        s = school("ABC School");
        year1 = year(s, 2024);
        year2 = year(s, 2025);
        five = schoolClass(s, "Class 5");
        six = schoolClass(s, "Class 6");
        fiveA = section(s, five, year1, "A");
        fiveB = section(s, five, year1, "B");
        sixA = section(s, six, year2, "A");
        repeatA = section(s, five, year2, "A");
        student1 = student(s, "s1@abc.test", "A1");
        student2 = student(s, "s2@abc.test", "A2");
        first = enrollmentService.createEnrollment(s, enrollment(student1, fiveA, year1, "1")).getId();
        second = enrollmentService.createEnrollment(s, enrollment(student2, fiveA, year1, "2")).getId();
    }

    private PromoteStudentsRequest.Item item(Long enrollmentId, Long sectionId, String roll) {
        PromoteStudentsRequest.Item item = new PromoteStudentsRequest.Item();
        item.setEnrollmentId(enrollmentId);
        item.setClassSectionId(sectionId);
        item.setRollNumber(roll);
        return item;
    }

    private PromoteStudentsRequest promotion(PromoteStudentsRequest.Item... items) {
        PromoteStudentsRequest r = new PromoteStudentsRequest();
        r.setItems(List.of(items));
        return r;
    }

    @Test
    void sectionTransfersKeepThePreviousPlacement() {
        var request = transfer(fiveB, "9");
        request.setEffectiveDate(date(2024, 9, 1));
        enrollmentService.transferSection(s, first, request);

        assertThat(enrollmentService.getTransfers(s, first)).singleElement().satisfies(t -> {
            assertThat(t.fromSectionId()).isEqualTo(fiveA);
            assertThat(t.toSectionId()).isEqualTo(fiveB);
            assertThat(t.fromRollNumber()).isEqualTo("1");
            assertThat(t.toRollNumber()).isEqualTo("9");
            assertThat(t.academicYearId()).isEqualTo(year1);
            assertThat(t.effectiveDate()).isEqualTo(date(2024, 9, 1));
        });

        var earlier = transfer(fiveA, "1");
        earlier.setEffectiveDate(date(2024, 8, 1));
        assertThatThrownBy(() -> enrollmentService.transferSection(s, first, earlier))
                .isInstanceOf(InvalidRequestException.class);
        assertThat(count("enrollment_section_transfers")).isEqualTo(1);
    }

    @Test
    void promotionAndRepeatingAddEnrollmentsWithoutRewritingOldOnes() {
        promotionService.promote(s, promotion(item(first, sixA, "1"), item(second, repeatA, "1")));

        var history = enrollmentService.getEnrollmentsByStudent(s, student1);
        assertThat(history).extracting(e -> e.getClassSectionId()).containsExactly(sixA, fiveA);
        assertThat(history).extracting(e -> e.getStatus().name()).containsExactly("ACTIVE", "COMPLETED");
        assertThat(enrollmentService.getEnrollmentsByStudent(s, student2))
                .extracting(e -> e.getClassSectionId()).containsExactly(repeatA, fiveA);
        assertThat(count("student_enrollments")).isEqualTo(4);
    }

    @Test
    void aFailingItemRollsTheWholeBatchBack() {
        assertThatThrownBy(() -> promotionService.promote(s,
                promotion(item(first, sixA, "1"), item(second, sixA, "1"))))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageStartingWith("Item 2");

        assertThat(count("student_enrollments")).isEqualTo(2);
        assertThat(enrollmentService.getEnrollmentById(s, first).getStatus().name()).isEqualTo("ACTIVE");
    }

    @Test
    void promotionMustTargetTheNextYear() {
        assertThatThrownBy(() -> promotionService.promote(s, promotion(item(first, fiveB, "5"))))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void anInactiveTeachersAssignmentCanBeClosedButNotExtended() {
        Long teacherId = teacher(s, "t@abc.test");
        Long assignment = teacherAssignmentService.createAssignment(s, subjectAssignment(
                teacherId, subject(s, "Maths"), fiveA, date(2024, 6, 1), date(2024, 12, 31))).getId();
        teacherService.updateActiveStatus(s, teacherId, false);

        assertThatThrownBy(() -> teacherAssignmentService.correctAssignment(s, assignment,
                correction(teacherId, date(2024, 6, 1), date(2025, 3, 31))))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> teacherAssignmentService.correctAssignment(s, assignment,
                correction(teacherId, date(2024, 6, 1), null)))
                .isInstanceOf(InvalidRequestException.class);
        teacherAssignmentService.correctAssignment(s, assignment,
                correction(teacherId, date(2024, 6, 1), date(2024, 10, 31)));
    }

    @Test
    void staleWritesAreRejectedInsteadOfOverwriting() {
        StudentEnrollment staleEnrollment = enrollmentRepository.findById(first).orElseThrow();
        jdbc.update("update student_enrollments set version = version + 1 where id = ?", first);
        staleEnrollment.setRollNumber("77");
        assertThatThrownBy(() -> enrollmentRepository.saveAndFlush(staleEnrollment))
                .isInstanceOf(OptimisticLockingFailureException.class);

        User staleUser = userRepository.findAll().get(0);
        jdbc.update("update users set version = version + 1 where id = ?", staleUser.getId());
        staleUser.setFullName("Overwritten");
        assertThatThrownBy(() -> userRepository.saveAndFlush(staleUser))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }
}
