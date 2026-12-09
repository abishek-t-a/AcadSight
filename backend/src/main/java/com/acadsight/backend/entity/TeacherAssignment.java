package com.acadsight.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(
        name = "teacher_assignments",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_teacher_assignment_subject_section",
                        columnNames = {"subject_id", "class_section_id"}
                )
        }
)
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

    public TeacherAssignment() {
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
}
