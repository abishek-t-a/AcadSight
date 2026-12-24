package com.acadsight.backend.dto;

public class ClassSectionResponse {

    private Long id;
    private Long schoolId;
    private Long schoolClassId;
    private String schoolClassName;
    private Long academicYearId;
    private String name;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSchoolId() { return schoolId; }
    public void setSchoolId(Long schoolId) { this.schoolId = schoolId; }

    public Long getSchoolClassId() { return schoolClassId; }
    public void setSchoolClassId(Long schoolClassId) { this.schoolClassId = schoolClassId; }

    public String getSchoolClassName() { return schoolClassName; }
    public void setSchoolClassName(String schoolClassName) { this.schoolClassName = schoolClassName; }

    public Long getAcademicYearId() { return academicYearId; }
    public void setAcademicYearId(Long academicYearId) { this.academicYearId = academicYearId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
