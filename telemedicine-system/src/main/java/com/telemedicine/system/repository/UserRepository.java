package com.telemedicine.system.repository;

import com.telemedicine.system.model.Role;
import com.telemedicine.system.model.User;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    /** Поиск по ФИО и логину, пустая строка означает «все». Врачи, которых нужно проверить, идут первыми. */
    @Query("""
            select u from User u left join Doctor d on d.user = u
            where :text = '' or locate(:text, lower(u.fullName)) > 0 or locate(:text, u.username) > 0
            order by case when u.enabled = true and d.approved = false then 0 else 1 end, u.createdAt desc, u.id desc
            """)
    Page<User> search(String text, Pageable pageable);
}
