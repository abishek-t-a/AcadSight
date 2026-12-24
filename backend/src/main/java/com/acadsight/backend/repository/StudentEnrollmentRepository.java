package com.acadsight.backend.repository;

import com.acadsight.backend.entity.EnrollmentStatus;
import com.acadsight.backend.entity.StudentEnrollment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentEnrollmentRepository extends JpaRepository<StudentEnrollment, Long> {

    boolean existsByStudent_IdAndAcademicYear_Id(Long studentProfileId, Long academicYearId);

    boolean existsByClassSection_IdAndRollNumber(Long classSectionId, String rollNumber);

    boolean existsByClassSection_IdAndRollNumberAndIdNot(Long classSectionId, String rollNumber, Long id);

    @EntityGraph(attributePaths = {"student", "student.user", "classSection", "classSection.schoolClass", "academicYear"})
    Optional<StudentEnrollment> findByIdAndClassSection_SchoolClass_School_Id(Long id, Long schoolId);

    // Rosters are ordered naturally (roll "2" before "10") in StudentEnrollmentService.
    @EntityGraph(attributePaths = {"student", "student.user", "classSection", "classSection.schoolClass", "academicYear"})
    List<StudentEnrollment> findAllByClassSection_Id(Long classSectionId);

    @EntityGraph(attributePaths = {"student", "student.user", "classSection", "classSection.schoolClass", "academicYear"})
    List<StudentEnrollment> findAllByClassSection_IdAndStatus(Long classSectionId, EnrollmentStatus status);

    @Query("select e from StudentEnrollment e join fetch e.student s join fetch s.user "
            + "join fetch e.classSection cs join fetch cs.schoolClass join fetch e.academicYear ay "
            + "where s.id = :studentId order by ay.startYear desc, e.id desc")
    List<StudentEnrollment> findHistoryByStudentId(@Param("studentId") Long studentId);
}
