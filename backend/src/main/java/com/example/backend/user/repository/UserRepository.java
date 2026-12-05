package com.example.backend.user.repository;

import com.example.backend.enums.Role;
import com.example.backend.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByUsername(String username);

    Optional<User> findByPhoneNumber(String phoneNumber);

    boolean existsByUsername(String username);

    boolean existsByPhoneNumber(String phoneNumber);

    List<User> findByRole(Role role);

    @Query("""
            SELECT u FROM User u
            WHERE (:role IS NULL OR u.role = :role)
              AND (:pattern = '' OR LOWER(u.username) LIKE :pattern OR LOWER(u.phoneNumber) LIKE :pattern)
            """)
    Page<User> findFiltered(@Param("role") Role role, @Param("pattern") String pattern, Pageable pageable);

    long countByRole(Role role);

    long countByCreatedAtAfter(LocalDateTime since);

    long countByLastActiveAtAfter(LocalDateTime since);

    @Modifying
    @Query("UPDATE User u SET u.lastActiveAt = :timestamp WHERE u.id = :userId")
    void touchLastActiveAt(@Param("userId") UUID userId, @Param("timestamp") LocalDateTime timestamp);
}
