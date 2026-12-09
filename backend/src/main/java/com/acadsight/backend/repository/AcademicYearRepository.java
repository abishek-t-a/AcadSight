package com.acadsight.backend.repository;

import com.acadsight.backend.entity.AcademicYear;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicYearRepository extends JpaRepository<AcademicYear, Long> {

    boolean existsBySchool_IdAndStartYearAndEndYear(Long schoolId, Integer startYear, Integer endYear);
}
