package com.acadsight.backend.repository;

import com.acadsight.backend.entity.ClassTeacherAssignment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ClassTeacherAssignmentRepository extends JpaRepository<ClassTeacherAssignment, Long> {

    String WITH_DETAILS = "select cta from ClassTeacherAssignment cta join fetch cta.teacher t join fetch t.user "
            + "join fetch cta.classSection cs join fetch cs.schoolClass join fetch cs.academicYear ";

    @Query(WITH_DETAILS + "where cta.id = :id and cs.schoolClass.school.id = :schoolId")
    Optional<ClassTeacherAssignment> findDetailedById(@Param("id") Long id, @Param("schoolId") Long schoolId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select cta from ClassTeacherAssignment cta "
            + "where cta.id = :id and cta.classSection.schoolClass.school.id = :schoolId")
    Optional<ClassTeacherAssignment> findByIdAndSchoolIdForUpdate(@Param("id") Long id, @Param("schoolId") Long schoolId);

    @Query(WITH_DETAILS + "where cs.id = :sectionId order by cta.startDate, cta.id")
    List<ClassTeacherAssignment> findAllBySectionId(@Param("sectionId") Long sectionId);

    @Query(WITH_DETAILS + "where cs.id = :sectionId and cta.startDate <= :date "
            + "and (cta.endDate is null or cta.endDate >= :date) order by cta.id")
    List<ClassTeacherAssignment> findAllBySectionIdActiveOn(@Param("sectionId") Long sectionId, @Param("date") LocalDate date);

    @Query(WITH_DETAILS + "where t.id = :teacherId order by cta.startDate desc, cta.id desc")
    List<ClassTeacherAssignment> findAllByTeacherId(@Param("teacherId") Long teacherId);

    @Query("select count(cta) from ClassTeacherAssignment cta where cta.classSection.id = :sectionId "
            + "and cta.id <> :excludeId and cta.startDate <= :endDate "
            + "and (cta.endDate is null or cta.endDate >= :startDate)")
    long countOverlapping(@Param("sectionId") Long sectionId, @Param("startDate") LocalDate startDate,
                          @Param("endDate") LocalDate endDate, @Param("excludeId") Long excludeId);

    @Query("select distinct cta.teacher.id from ClassTeacherAssignment cta where cta.teacher.school.id = :schoolId "
            + "and cta.startDate <= :date and (cta.endDate is null or cta.endDate >= :date)")
    List<Long> findTeacherIdsWithAssignmentActiveOn(@Param("schoolId") Long schoolId, @Param("date") LocalDate date);

    // Teacher access to students: an assignment in force today, in the school's current academic year.
    @Query("select count(a) from ClassTeacherAssignment a where a.teacher.id = :teacherId and a.classSection.id = :sectionId "
            + "and a.classSection.academicYear.id = a.classSection.schoolClass.school.currentAcademicYear.id "
            + "and a.startDate <= :date and (a.endDate is null or a.endDate >= :date)")
    long countActiveInCurrentYear(@Param("teacherId") Long teacherId, @Param("sectionId") Long sectionId,
                                  @Param("date") LocalDate date);
}
