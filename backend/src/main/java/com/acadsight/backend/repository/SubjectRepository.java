package com.acadsight.backend.repository;

import com.acadsight.backend.entity.Subject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubjectRepository extends JpaRepository<Subject, Long> {

    boolean existsBySchool_IdAndName(Long schoolId, String name);

    List<Subject> findAllBySchool_IdOrderByNameAsc(Long schoolId);
}
