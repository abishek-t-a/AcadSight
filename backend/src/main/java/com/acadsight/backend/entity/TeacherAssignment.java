package com.acadsight.backend.entity;

import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
// Overlap/duplicate prevention is enforced by the exclusion constraint
// ex_teacher_assignment_no_overlap (see Flyway migration V2).
@Table(name = "teacher_assignments")
public class TeacherAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_profile_id", nullable = false)
    private TeacherProfile teacher;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_section_id", nullable = false)
    private ClassSection classSection;

    // Inclusive date range; a null endDate means the assignment has no defined end.
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    public TeacherAssignment() {
    }

    public boolean isActiveOn(LocalDate date) {
        return !startDate.isAfter(date) && (endDate == null || !endDate.isBefore(date));
    }

    // Getters

    public Long getId() {
        return id;
    }

    public TeacherProfile getTeacher() {
        return teacher;
    }

    public Subject getSubject() {
        return subject;
    }

    public ClassSection getClassSection() {
        return classSection;
    }

    // Setters

    public void setTeacher(TeacherProfile teacher) {
        this.teacher = teacher;
    }

    public void setSubject(Subject subject) {
        this.subject = subject;
    }

    public void setClassSection(ClassSection classSection) {
        this.classSection = classSection;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }
}
