package com.acadsight.backend.repository;

import com.acadsight.backend.entity.TeacherAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TeacherAssignmentRepository extends JpaRepository<TeacherAssignment, Long> {

    boolean existsBySubject_IdAndClassSection_Id(Long subjectId, Long classSectionId);

    List<TeacherAssignment> findAllByClassSection_Id(Long classSectionId);
}
