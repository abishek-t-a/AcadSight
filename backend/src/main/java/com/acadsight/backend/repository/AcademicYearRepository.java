package com.acadsight.backend.repository;

import com.acadsight.backend.entity.AcademicYear;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AcademicYearRepository extends JpaRepository<AcademicYear, Long> {

    boolean existsBySchool_IdAndStartYearAndEndYear(Long schoolId, Integer startYear, Integer endYear);

    List<AcademicYear> findAllBySchool_IdOrderByStartYearAsc(Long schoolId);

    Optional<AcademicYear> findByIdAndSchool_Id(Long id, Long schoolId);
}
