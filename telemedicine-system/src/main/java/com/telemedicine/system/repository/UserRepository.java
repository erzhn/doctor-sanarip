package com.telemedicine.system.repository;

import com.telemedicine.system.model.Role;
import com.telemedicine.system.model.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByRole(Role role);

    long countByRole(Role role);

    List<User> findByRoleAndEnabledTrue(Role role);

    List<User> findAllByOrderByCreatedAtDesc();
}
