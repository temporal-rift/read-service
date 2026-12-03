package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface GameVictoryRulesJpaRepository extends JpaRepository<GameVictoryRulesEntity, UUID> {

    @Transactional
    @Modifying
    @Query(value = """
                    INSERT INTO game_victory_rules
                      (game_id, standings_format, placement_awards, normal_victory, win_score_threshold)
                    VALUES (:gameId, :format, CAST(:awards AS jsonb), :normalVictory, :threshold)
                    ON CONFLICT (game_id) DO NOTHING
                    """, nativeQuery = true)
    void insertIfAbsent(UUID gameId, String format, String awards, boolean normalVictory, Integer threshold);
}
