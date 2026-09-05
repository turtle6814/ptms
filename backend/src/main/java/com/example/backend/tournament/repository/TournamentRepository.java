package com.example.backend.tournament.repository;

import com.example.backend.tournament.entity.Tournament;
import com.example.backend.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TournamentRepository extends JpaRepository<Tournament, UUID> {
    List<Tournament> findByOwner(User owner);
}
