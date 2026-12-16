package com.acadsight.backend.repository;

import com.acadsight.backend.entity.SchoolClass;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SchoolClassRepository extends JpaRepository<SchoolClass, Long> {

    boolean existsBySchool_IdAndName(Long schoolId, String name);

    List<SchoolClass> findAllBySchool_IdOrderByNameAsc(Long schoolId);
}
