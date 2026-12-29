package com.acadsight.backend.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "student_enrollments",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_student_enrollment_year",
                        columnNames = {"student_profile_id", "academic_year_id"}
                ),
                @UniqueConstraint(
                        name = "uk_enrollment_roll_number",
                        columnNames = {"class_section_id", "roll_number"}
                )
        }
)
public class StudentEnrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_profile_id", nullable = false)
    private StudentProfile student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_section_id", nullable = false)
    private ClassSection classSection;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "academic_year_id", nullable = false)
    private AcademicYear academicYear;

    @Column(nullable = false, length = 30)
    private String rollNumber;

    @Column(nullable = false)
    private LocalDateTime enrolledAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EnrollmentStatus status = EnrollmentStatus.ACTIVE;

    // Optimistic locking: a transfer racing a withdrawal cannot overwrite it.
    @Version
    @Column(nullable = false)
    private Long version;

    public StudentEnrollment() {
    }

    @PrePersist
    private void onCreate() {
        if (enrolledAt == null) {
            enrolledAt = LocalDateTime.now();
        }
    }

    // Getters

    public Long getId() {
        return id;
    }

    public StudentProfile getStudent() {
        return student;
    }

    public ClassSection getClassSection() {
        return classSection;
    }

    public AcademicYear getAcademicYear() {
        return academicYear;
    }

    public String getRollNumber() {
        return rollNumber;
    }

    public LocalDateTime getEnrolledAt() {
        return enrolledAt;
    }

    public EnrollmentStatus getStatus() {
        return status;
    }

    // Setters

    public void setStudent(StudentProfile student) {
        this.student = student;
    }

    public void setClassSection(ClassSection classSection) {
        this.classSection = classSection;
    }

    public void setAcademicYear(AcademicYear academicYear) {
        this.academicYear = academicYear;
    }

    public void setRollNumber(String rollNumber) {
        this.rollNumber = rollNumber;
    }

    public void setEnrolledAt(LocalDateTime enrolledAt) {
        this.enrolledAt = enrolledAt;
    }

    public void setStatus(EnrollmentStatus status) {
        this.status = status;
    }
}
