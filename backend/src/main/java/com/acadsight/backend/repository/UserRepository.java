package com.acadsight.backend.repository;

import com.acadsight.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    java.util.Optional<com.acadsight.backend.entity.User> findByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);
}
