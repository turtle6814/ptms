package com.example.backend.match.repository;

import com.example.backend.match.entity.BracketSlotSource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BracketSlotSourceRepository extends JpaRepository<BracketSlotSource, UUID> {
    List<BracketSlotSource> findBySourcePoolIdAndSourceRank(UUID sourcePoolId, int sourceRank);

    List<BracketSlotSource> findByBracketMatch_Event_IdAndWildcardRank(UUID eventId, Integer wildcardRank);

    List<BracketSlotSource> findByBracketMatch_Id(UUID matchId);
}
