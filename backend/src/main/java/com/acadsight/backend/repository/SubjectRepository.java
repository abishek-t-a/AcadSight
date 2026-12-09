package com.acadsight.backend.repository;

import com.acadsight.backend.entity.Subject;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubjectRepository extends JpaRepository<Subject, Long> {

    boolean existsBySchool_IdAndName(Long schoolId, String name);
}
