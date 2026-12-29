package com.acadsight.backend.security;

import com.acadsight.backend.entity.EnrollmentStatus;
import com.acadsight.backend.entity.RoleName;
import com.acadsight.backend.repository.ClassTeacherAssignmentRepository;
import com.acadsight.backend.repository.StudentEnrollmentRepository;
import com.acadsight.backend.repository.TeacherAssignmentRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/**
 * All ownership rules, referenced from @PreAuthorize as @access. The school boundary
 * has already been checked (TenantInterceptor) before these run.
 */
@Component("access")
@Transactional(readOnly = true)
public class AccessPolicy {

    private final TeacherAssignmentRepository subjectAssignments;
    private final ClassTeacherAssignmentRepository classAssignments;
    private final StudentEnrollmentRepository enrollments;
    private final Clock clock;

    public AccessPolicy(TeacherAssignmentRepository subjectAssignments,
                        ClassTeacherAssignmentRepository classAssignments,
                        StudentEnrollmentRepository enrollments,
                        Clock clock) {
        this.subjectAssignments = subjectAssignments;
        this.classAssignments = classAssignments;
        this.enrollments = enrollments;
        this.clock = clock;
    }

    public boolean isAdmin() {
        return CurrentUser.require().hasRole(RoleName.ADMIN);
    }

    public boolean isTeacherSelf(Long teacherId) {
        Long own = teacherId();
        return own != null && own.equals(teacherId);
    }

    public boolean isStudentSelf(Long studentId) {
        AcadSightPrincipal user = CurrentUser.require();
        return user.hasRole(RoleName.STUDENT) && studentId.equals(user.getStudentProfileId());
    }

    /** Subject teacher or class teacher of the section. */
    public boolean teaches(Long sectionId) {
        Long teacher = teacherId();
        return teacher != null
                && (subjectAssignments.countActiveInCurrentYear(teacher, sectionId, today()) > 0
                || isClassTeacher(sectionId));
    }

    public boolean isClassTeacher(Long sectionId) {
        Long teacher = teacherId();
        return teacher != null && classAssignments.countActiveInCurrentYear(teacher, sectionId, today()) > 0;
    }

    public boolean isClassTeacherOfStudent(Long studentId) {
        return teacherId() != null && enrollments.findHistoryByStudentId(studentId).stream()
                .anyMatch(e -> e.getStatus() == EnrollmentStatus.ACTIVE && isClassTeacher(e.getClassSection().getId()));
    }

    public boolean canViewRoster(Long sectionId) {
        return isAdmin() || teaches(sectionId);
    }

    public boolean canViewStudent(Long studentId) {
        return isAdmin() || isStudentSelf(studentId) || isClassTeacherOfStudent(studentId);
    }

    public boolean canViewEnrollment(Long enrollmentId) {
        return isAdmin() || enrollments.findById(enrollmentId)
                .map(e -> isStudentSelf(e.getStudent().getId())
                        || (e.getStatus() == EnrollmentStatus.ACTIVE && isClassTeacher(e.getClassSection().getId())))
                .orElse(false);
    }

    public boolean canViewSubjectAssignment(Long assignmentId) {
        return isAdmin() || subjectAssignments.findById(assignmentId)
                .map(a -> isTeacherSelf(a.getTeacher().getId()))
                .orElse(false);
    }

    public boolean canViewClassAssignment(Long assignmentId) {
        return isAdmin() || classAssignments.findById(assignmentId)
                .map(a -> isTeacherSelf(a.getTeacher().getId()))
                .orElse(false);
    }

    private Long teacherId() {
        AcadSightPrincipal user = CurrentUser.require();
        return user.hasRole(RoleName.TEACHER) ? user.getTeacherProfileId() : null;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
