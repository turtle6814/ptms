package com.example.backend.event.repository;

import com.example.backend.enums.EventStatus;
import com.example.backend.event.entity.Event;
import com.example.backend.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface EventRepository extends JpaRepository<Event, UUID> {

    @Query("""
            SELECT e FROM Event e
            WHERE e.tournament.owner = :owner
              AND (:status IS NULL OR e.status = :status)
              AND (:tournamentId IS NULL OR e.tournament.id = :tournamentId)
            """)
    Page<Event> findByOwnerFiltered(@Param("owner") User owner,
                                    @Param("status") EventStatus status,
                                    @Param("tournamentId") UUID tournamentId,
                                    Pageable pageable);

    @Query("""
            SELECT e FROM Event e
            WHERE (:status IS NULL OR e.status = :status)
              AND (:tournamentId IS NULL OR e.tournament.id = :tournamentId)
            """)
    Page<Event> findAllFiltered(@Param("status") EventStatus status,
                                @Param("tournamentId") UUID tournamentId,
                                Pageable pageable);

    long countByStatus(EventStatus status);

    long countByTournamentOwner(User owner);

    long countByTournamentOwnerAndStatus(User owner, EventStatus status);
}
