package com.acadsight.backend.repository;

import com.acadsight.backend.entity.ClassTeacherAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClassTeacherAssignmentRepository extends JpaRepository<ClassTeacherAssignment, Long> {

    Optional<ClassTeacherAssignment> findByClassSection_Id(Long classSectionId);
}
