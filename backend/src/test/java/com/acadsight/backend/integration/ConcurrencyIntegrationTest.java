package com.acadsight.backend.integration;

import com.acadsight.backend.exception.DuplicateResourceException;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Two real transactions started together: exactly one of them may win. */
class ConcurrencyIntegrationTest extends IntegrationTestBase {

    @RepeatedTest(5)
    void concurrentOverlappingSubjectAssignmentsCommitOnlyOnce() throws Exception {
        Long s = school("ABC School");
        Long section = section(s, schoolClass(s, "Class 5"), year(s, 2026), "A");
        Long maths = subject(s, "Maths");
        Long t1 = teacher(s, "t1@example.com");
        Long t2 = teacher(s, "t2@example.com");

        race(() -> teacherAssignmentService.createAssignment(
                        s, subjectAssignment(t1, maths, section, date(2026, 6, 1), null)),
                () -> teacherAssignmentService.createAssignment(
                        s, subjectAssignment(t2, maths, section, date(2026, 7, 1), null)));

        assertThat(count("teacher_assignments")).isEqualTo(1);
    }

    @RepeatedTest(5)
    void concurrentClassTeacherAssignmentsCommitOnlyOnce() throws Exception {
        Long s = school("ABC School");
        Long section = section(s, schoolClass(s, "Class 5"), year(s, 2026), "A");
        Long t1 = teacher(s, "t1@example.com");
        Long t2 = teacher(s, "t2@example.com");

        race(() -> classTeacherAssignmentService.createAssignment(
                        s, classTeacher(t1, section, date(2026, 6, 1), null)),
                () -> classTeacherAssignmentService.createAssignment(
                        s, classTeacher(t2, section, date(2026, 6, 1), null)));

        assertThat(count("class_teacher_assignments")).isEqualTo(1);
    }

    @RepeatedTest(5)
    void concurrentEnrollmentsOfOneStudentCommitOnlyOnce() throws Exception {
        Long s = school("ABC School");
        Long y = year(s, 2026);
        Long classId = schoolClass(s, "Class 5");
        Long a = section(s, classId, y, "A");
        Long b = section(s, classId, y, "B");
        Long st = student(s, "s1@example.com", "A1");

        race(() -> enrollmentService.createEnrollment(s, enrollment(st, a, y, "1")),
                () -> enrollmentService.createEnrollment(s, enrollment(st, b, y, "1")));

        assertThat(count("student_enrollments")).isEqualTo(1);
    }

    private void race(Callable<?> first, Callable<?> second) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> results = new ArrayList<>();
            for (Callable<?> task : List.of(first, second)) {
                results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return task.call();
                }));
            }
            List<Throwable> failures = new ArrayList<>();
            for (Future<?> result : results) {
                try {
                    result.get(30, TimeUnit.SECONDS);
                } catch (ExecutionException e) {
                    failures.add(e.getCause());
                }
            }
            assertThat(failures).hasSize(1);
            // both types are reported to API clients as 409
            assertThat(failures.get(0)).isInstanceOfAny(
                    DuplicateResourceException.class, DataIntegrityViolationException.class);
        } finally {
            pool.shutdownNow();
        }
    }
}
