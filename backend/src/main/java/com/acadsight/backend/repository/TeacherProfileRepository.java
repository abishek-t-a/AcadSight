package com.acadsight.backend.repository;

import com.acadsight.backend.entity.TeacherProfile;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TeacherProfileRepository extends JpaRepository<TeacherProfile, Long> {

    Optional<TeacherProfile> findByUser_Id(Long userId);

    @EntityGraph(attributePaths = "user")
    Optional<TeacherProfile> findByIdAndSchool_Id(Long id, Long schoolId);

    boolean existsBySchool_IdAndEmployeeNumber(Long schoolId, String employeeNumber);

    boolean existsBySchool_IdAndEmployeeNumberAndIdNot(Long schoolId, String employeeNumber, Long id);

    @Query("select t from TeacherProfile t join fetch t.user u where t.school.id = :schoolId order by u.fullName, t.id")
    List<TeacherProfile> findAllBySchoolId(@Param("schoolId") Long schoolId);

    @Query("select t from TeacherProfile t join fetch t.user u "
            + "where t.school.id = :schoolId and u.active = :active order by u.fullName, t.id")
    List<TeacherProfile> findAllBySchoolIdAndActive(@Param("schoolId") Long schoolId, @Param("active") boolean active);
}
