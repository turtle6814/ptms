package com.example.backend.tournament.repository;

import com.example.backend.tournament.entity.Tournament;
import com.example.backend.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TournamentRepository extends JpaRepository<Tournament, UUID> {
    List<Tournament> findByOwner(User owner);

    long countByOwner(User owner);

    @Query("""
            SELECT t FROM Tournament t
            WHERE t.owner = :owner
              AND (:pattern = '' OR LOWER(t.name) LIKE :pattern)
            """)
    Page<Tournament> findByOwnerFiltered(@Param("owner") User owner, @Param("pattern") String pattern, Pageable pageable);

    @Query("""
            SELECT t FROM Tournament t
            WHERE (:pattern = '' OR LOWER(t.name) LIKE :pattern)
            """)
    Page<Tournament> findAllFiltered(@Param("pattern") String pattern, Pageable pageable);
}
