package com.acadsight.backend.dto;

import com.acadsight.backend.entity.EnrollmentStatus;
import java.time.LocalDateTime;

public class StudentEnrollmentResponse {

    private Long id;

    private Long studentProfileId;

    private String studentName;

    private String admissionNumber;

    private Long schoolId;

    private Long classSectionId;

    private String sectionName;

    private Long schoolClassId;

    private String schoolClassName;

    private Long academicYearId;

    private Integer academicYearStartYear;

    private Integer academicYearEndYear;

    private String rollNumber;

    private EnrollmentStatus status;

    private LocalDateTime enrolledAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getStudentProfileId() { return studentProfileId; }
    public void setStudentProfileId(Long studentProfileId) { this.studentProfileId = studentProfileId; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getAdmissionNumber() { return admissionNumber; }
    public void setAdmissionNumber(String admissionNumber) { this.admissionNumber = admissionNumber; }

    public Long getSchoolId() { return schoolId; }
    public void setSchoolId(Long schoolId) { this.schoolId = schoolId; }

    public Long getClassSectionId() { return classSectionId; }
    public void setClassSectionId(Long classSectionId) { this.classSectionId = classSectionId; }

    public String getSectionName() { return sectionName; }
    public void setSectionName(String sectionName) { this.sectionName = sectionName; }

    public Long getSchoolClassId() { return schoolClassId; }
    public void setSchoolClassId(Long schoolClassId) { this.schoolClassId = schoolClassId; }

    public String getSchoolClassName() { return schoolClassName; }
    public void setSchoolClassName(String schoolClassName) { this.schoolClassName = schoolClassName; }

    public Long getAcademicYearId() { return academicYearId; }
    public void setAcademicYearId(Long academicYearId) { this.academicYearId = academicYearId; }

    public Integer getAcademicYearStartYear() { return academicYearStartYear; }
    public void setAcademicYearStartYear(Integer academicYearStartYear) { this.academicYearStartYear = academicYearStartYear; }

    public Integer getAcademicYearEndYear() { return academicYearEndYear; }
    public void setAcademicYearEndYear(Integer academicYearEndYear) { this.academicYearEndYear = academicYearEndYear; }

    public String getRollNumber() { return rollNumber; }
    public void setRollNumber(String rollNumber) { this.rollNumber = rollNumber; }

    public EnrollmentStatus getStatus() { return status; }
    public void setStatus(EnrollmentStatus status) { this.status = status; }

    public LocalDateTime getEnrolledAt() { return enrolledAt; }
    public void setEnrolledAt(LocalDateTime enrolledAt) { this.enrolledAt = enrolledAt; }
}
