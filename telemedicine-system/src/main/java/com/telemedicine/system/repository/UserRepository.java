package com.telemedicine.system.repository;

import com.telemedicine.system.model.Role;
import com.telemedicine.system.model.User;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    /** Блокирует пользователя до конца транзакции: его записи и заказы оформляются по очереди. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(Long id);

    boolean existsByUsername(String username);

    boolean existsByRole(Role role);

    long countByRole(Role role);

    List<User> findByRoleAndEnabledTrue(Role role);

    List<User> findAllByOrderByCreatedAtDesc();
}
