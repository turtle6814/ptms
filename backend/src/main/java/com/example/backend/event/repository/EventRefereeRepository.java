package com.example.backend.event.repository;

import com.example.backend.event.entity.EventReferee;
import com.example.backend.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface EventRefereeRepository extends JpaRepository<EventReferee, UUID> {
    List<EventReferee> findByEventId(UUID eventId);

    List<EventReferee> findByRefereeUsername(String username);

    boolean existsByEventIdAndRefereeUsername(UUID eventId, String username);

    boolean existsByEventIdAndRefereeId(UUID eventId, UUID refereeId);

    void deleteByEventIdAndRefereeId(UUID eventId, UUID refereeId);

    void deleteByRefereeId(UUID refereeId);

    @Query("SELECT COUNT(DISTINCT er.referee.id) FROM EventReferee er WHERE er.event.tournament.owner = :owner")
    long countDistinctRefereesByTournamentOwner(@Param("owner") User owner);

    @Query("SELECT COUNT(DISTINCT er.referee.id) FROM EventReferee er")
    long countDistinctReferees();
}
