package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface ActorRoundPlanJpaRepository extends JpaRepository<ActorRoundPlanEntity, UUID> {
    List<ActorRoundPlanEntity> findByGameIdAndPlayerIdAndEraNumber(UUID gameId, UUID playerId, int eraNumber);

    @Modifying
    @Query("delete from ActorRoundPlanEntity plan where plan.gameId = :gameId and plan.eraNumber <= :eraNumber")
    void deleteThroughEra(@Param("gameId") UUID gameId, @Param("eraNumber") int eraNumber);

    @Modifying
    @Query("delete from ActorRoundPlanEntity plan where plan.gameId = :gameId")
    void deleteAllForGame(@Param("gameId") UUID gameId);

    boolean existsByGameIdAndPlayerIdAndEraNumberAndRoundNumber(
            UUID gameId, UUID playerId, int eraNumber, int roundNumber);
}
