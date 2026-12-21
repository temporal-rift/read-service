package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface ActorRoundPlanJpaRepository extends JpaRepository<ActorRoundPlanEntity, UUID> {
    List<ActorRoundPlanEntity> findByGameIdAndPlayerIdAndEraNumber(UUID gameId, UUID playerId, int eraNumber);

    void deleteByGameIdAndEraNumberLessThanEqual(UUID gameId, int eraNumber);

    void deleteByGameId(UUID gameId);

    @Modifying
    @Query(value = """
            INSERT INTO actor_round_plan (id, game_id, player_id, era_number, round_number, plan)
            VALUES (:id, :gameId, :playerId, :eraNumber, :roundNumber, CAST(:plan AS jsonb))
            ON CONFLICT (game_id, player_id, era_number, round_number) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(UUID id, UUID gameId, UUID playerId, int eraNumber, int roundNumber, String plan);
}
