package com.acadsight.backend.repository;

import com.acadsight.backend.entity.User;
import com.acadsight.backend.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRoleRepository extends JpaRepository<UserRole, Long> {

    @Query("select ur.role.name from UserRole ur where ur.user.id = :userId")
    List<String> findRoleNames(@Param("userId") Long userId);

    Optional<UserRole> findByUser_IdAndRole_Name(Long userId, String roleName);

    @Query("select u from UserRole ur join ur.user u where ur.role.name = 'ADMIN' "
            + "and u.school.id = :schoolId order by u.fullName, u.id")
    List<User> findAdmins(@Param("schoolId") Long schoolId);

    @Query("select count(ur) from UserRole ur where ur.role.name = 'ADMIN' and ur.user.active = true "
            + "and ur.user.school.id = :schoolId and ur.user.id <> :excludedUserId")
    long countActiveAdminsExcluding(@Param("schoolId") Long schoolId, @Param("excludedUserId") Long excludedUserId);
}
