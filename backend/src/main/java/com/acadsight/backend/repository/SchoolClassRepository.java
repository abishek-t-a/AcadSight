package com.acadsight.backend.repository;

import com.acadsight.backend.entity.SchoolClass;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SchoolClassRepository extends JpaRepository<SchoolClass, Long> {

    boolean existsBySchool_IdAndName(Long schoolId, String name);
}
