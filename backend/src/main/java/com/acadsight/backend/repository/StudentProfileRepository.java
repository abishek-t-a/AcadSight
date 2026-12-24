package com.acadsight.backend.repository;

import com.acadsight.backend.entity.StudentProfile;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentProfileRepository extends JpaRepository<StudentProfile, Long> {

    Optional<StudentProfile> findByUser_Id(Long userId);

    @EntityGraph(attributePaths = "user")
    Optional<StudentProfile> findByIdAndSchool_Id(Long id, Long schoolId);

    boolean existsBySchool_IdAndAdmissionNumber(Long schoolId, String admissionNumber);

    boolean existsBySchool_IdAndAdmissionNumberAndIdNot(Long schoolId, String admissionNumber, Long id);

    @Query("select s from StudentProfile s join fetch s.user u where s.school.id = :schoolId order by u.fullName, s.id")
    List<StudentProfile> findAllBySchoolId(@Param("schoolId") Long schoolId);

    @Query("select s from StudentProfile s join fetch s.user u "
            + "where s.school.id = :schoolId and u.active = :active order by u.fullName, s.id")
    List<StudentProfile> findAllBySchoolIdAndActive(@Param("schoolId") Long schoolId, @Param("active") boolean active);
}
