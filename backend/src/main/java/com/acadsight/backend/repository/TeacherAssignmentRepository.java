package com.acadsight.backend.repository;

import com.acadsight.backend.entity.TeacherAssignment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TeacherAssignmentRepository extends JpaRepository<TeacherAssignment, Long> {

    String WITH_DETAILS = "select ta from TeacherAssignment ta join fetch ta.teacher t join fetch t.user join fetch ta.subject "
            + "join fetch ta.classSection cs join fetch cs.schoolClass join fetch cs.academicYear ";

    @Query(WITH_DETAILS + "where ta.id = :id and cs.schoolClass.school.id = :schoolId")
    Optional<TeacherAssignment> findDetailedById(@Param("id") Long id, @Param("schoolId") Long schoolId);

    // Row lock for end / reassign / correct. Deliberately without fetch joins so
    // only the assignment row is locked; associations load lazily in the transaction.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select ta from TeacherAssignment ta where ta.id = :id and ta.classSection.schoolClass.school.id = :schoolId")
    Optional<TeacherAssignment> findByIdAndSchoolIdForUpdate(@Param("id") Long id, @Param("schoolId") Long schoolId);

    @Query(WITH_DETAILS + "where cs.id = :sectionId order by ta.startDate, ta.id")
    List<TeacherAssignment> findAllBySectionId(@Param("sectionId") Long sectionId);

    @Query(WITH_DETAILS + "where cs.id = :sectionId and ta.startDate <= :date "
            + "and (ta.endDate is null or ta.endDate >= :date) order by ta.id")
    List<TeacherAssignment> findAllBySectionIdActiveOn(@Param("sectionId") Long sectionId, @Param("date") LocalDate date);

    @Query(WITH_DETAILS + "where t.id = :teacherId order by ta.startDate desc, ta.id desc")
    List<TeacherAssignment> findAllByTeacherId(@Param("teacherId") Long teacherId);

    // Counts rows overlapping the inclusive range [startDate, endDate] for the same subject and section.
    @Query("select count(ta) from TeacherAssignment ta where ta.subject.id = :subjectId "
            + "and ta.classSection.id = :sectionId and ta.id <> :excludeId "
            + "and ta.startDate <= :endDate and (ta.endDate is null or ta.endDate >= :startDate)")
    long countOverlapping(@Param("subjectId") Long subjectId, @Param("sectionId") Long sectionId,
                          @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate,
                          @Param("excludeId") Long excludeId);

    @Query("select distinct ta.teacher.id from TeacherAssignment ta where ta.teacher.school.id = :schoolId "
            + "and ta.startDate <= :date and (ta.endDate is null or ta.endDate >= :date)")
    List<Long> findTeacherIdsWithAssignmentActiveOn(@Param("schoolId") Long schoolId, @Param("date") LocalDate date);

    // Teacher access to students: an assignment in force today, in the school's current academic year.
    @Query("select count(a) from TeacherAssignment a where a.teacher.id = :teacherId and a.classSection.id = :sectionId "
            + "and a.classSection.academicYear.id = a.classSection.schoolClass.school.currentAcademicYear.id "
            + "and a.startDate <= :date and (a.endDate is null or a.endDate >= :date)")
    long countActiveInCurrentYear(@Param("teacherId") Long teacherId, @Param("sectionId") Long sectionId,
                                  @Param("date") LocalDate date);
}
