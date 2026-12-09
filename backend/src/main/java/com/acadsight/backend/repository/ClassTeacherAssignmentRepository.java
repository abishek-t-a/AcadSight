package com.acadsight.backend.repository;

import com.acadsight.backend.entity.ClassTeacherAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassTeacherAssignmentRepository extends JpaRepository<ClassTeacherAssignment, Long> {

    boolean existsByClassSection_Id(Long classSectionId);
}
