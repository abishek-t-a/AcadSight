package com.acadsight.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(
        name = "teacher_profiles",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_teacher_profile_school_employee",
                        columnNames = {"school_id", "employee_number"}
                )
        }
)
public class TeacherProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            unique = true
    )
    private User user;

    // Denormalised from user.school so employee numbers can be unique per
    // school; the database keeps it consistent with the user's school.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "school_id", nullable = false)
    private School school;

    @Column(length = 50)
    private String employeeNumber;

    public TeacherProfile() {
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public School getSchool() {
        return school;
    }

    public void setSchool(School school) {
        this.school = school;
    }

    public String getEmployeeNumber() {
        return employeeNumber;
    }

    public void setEmployeeNumber(String employeeNumber) {
        this.employeeNumber = employeeNumber;
    }
}
