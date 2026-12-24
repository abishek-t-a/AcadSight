package com.acadsight.backend.dto;

import java.time.LocalDate;

public class TeacherAssignmentResponse {

    private Long id;

    private Long schoolId;

    private Long teacherProfileId;

    private String teacherName;

    private Long subjectId;

    private String subjectName;

    private Long classSectionId;

    private String sectionName;

    private Long schoolClassId;

    private String schoolClassName;

    private Long academicYearId;

    private Integer academicYearStartYear;

    private Integer academicYearEndYear;

    private LocalDate startDate;

    private LocalDate endDate;

    private boolean current;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSchoolId() { return schoolId; }
    public void setSchoolId(Long schoolId) { this.schoolId = schoolId; }

    public Long getTeacherProfileId() { return teacherProfileId; }
    public void setTeacherProfileId(Long teacherProfileId) { this.teacherProfileId = teacherProfileId; }

    public String getTeacherName() { return teacherName; }
    public void setTeacherName(String teacherName) { this.teacherName = teacherName; }

    public Long getSubjectId() { return subjectId; }
    public void setSubjectId(Long subjectId) { this.subjectId = subjectId; }

    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }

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

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public boolean isCurrent() { return current; }
    public void setCurrent(boolean current) { this.current = current; }
}
