package com.acadsight.backend.repository;

import com.acadsight.backend.entity.ClassSection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClassSectionRepository extends JpaRepository<ClassSection, Long> {

    boolean existsBySchoolClass_IdAndAcademicYear_IdAndName(Long schoolClassId, Long academicYearId, String name);

    List<ClassSection> findAllBySchoolClass_IdAndAcademicYear_IdOrderByNameAsc(
            Long schoolClassId, Long academicYearId
    );
}
