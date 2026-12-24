package com.acadsight.backend.repository;

import com.acadsight.backend.entity.ClassSection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ClassSectionRepository extends JpaRepository<ClassSection, Long> {

    boolean existsBySchoolClass_IdAndAcademicYear_IdAndName(Long schoolClassId, Long academicYearId, String name);

    // Ordered naturally in ClassSectionService.
    @EntityGraph(attributePaths = {"schoolClass", "academicYear"})
    List<ClassSection> findAllBySchoolClass_IdAndAcademicYear_Id(Long schoolClassId, Long academicYearId);

    @EntityGraph(attributePaths = {"schoolClass", "academicYear"})
    Optional<ClassSection> findByIdAndSchoolClass_School_Id(Long id, Long schoolId);

    // Serialises assignment-lifecycle operations on one section.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select cs from ClassSection cs where cs.id = :id and cs.schoolClass.school.id = :schoolId")
    Optional<ClassSection> findByIdAndSchoolIdForUpdate(@Param("id") Long id, @Param("schoolId") Long schoolId);
}
