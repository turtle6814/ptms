package com.example.backend.event.repository;

import com.example.backend.event.entity.Team;
import com.example.backend.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TeamRepository extends JpaRepository<Team, UUID> {
    long countByEventId(UUID eventId);

    long countByEventTournamentOwner(User owner);
}
