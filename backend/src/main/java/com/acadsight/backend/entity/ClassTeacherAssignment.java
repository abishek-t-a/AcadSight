package com.acadsight.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(
        name = "class_teacher_assignments",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_class_teacher_assignment_section",
                        columnNames = "class_section_id"
                )
        }
)
public class ClassTeacherAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_profile_id", nullable = false)
    private TeacherProfile teacher;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_section_id", nullable = false)
    private ClassSection classSection;

    public ClassTeacherAssignment() {
    }

    public Long getId() {
        return id;
    }

    public TeacherProfile getTeacher() {
        return teacher;
    }

    public void setTeacher(TeacherProfile teacher) {
        this.teacher = teacher;
    }

    public ClassSection getClassSection() {
        return classSection;
    }

    public void setClassSection(ClassSection classSection) {
        this.classSection = classSection;
    }
}
