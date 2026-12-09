package com.acadsight.backend.repository;

import com.acadsight.backend.entity.StudentEnrollment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentEnrollmentRepository extends JpaRepository<StudentEnrollment, Long> {

    boolean existsByStudent_IdAndAcademicYear_Id(Long studentId, Long academicYearId);

    boolean existsByClassSection_IdAndRollNumber(Long classSectionId, String rollNumber);
}
