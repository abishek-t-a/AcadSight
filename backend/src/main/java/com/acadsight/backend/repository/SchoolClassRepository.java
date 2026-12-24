package com.acadsight.backend.repository;

import com.acadsight.backend.entity.SchoolClass;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SchoolClassRepository extends JpaRepository<SchoolClass, Long> {

    boolean existsBySchool_IdAndName(Long schoolId, String name);

    // Ordered naturally ("Class 2" before "Class 10") in SchoolClassService.
    List<SchoolClass> findAllBySchool_Id(Long schoolId);

    Optional<SchoolClass> findByIdAndSchool_Id(Long id, Long schoolId);
}
