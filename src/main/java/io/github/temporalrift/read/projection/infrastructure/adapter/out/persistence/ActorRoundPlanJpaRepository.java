package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface ActorRoundPlanJpaRepository extends JpaRepository<ActorRoundPlanEntity, UUID> {
    List<ActorRoundPlanEntity> findByGameIdAndPlayerIdAndEraNumber(UUID gameId, UUID playerId, int eraNumber);

    void deleteByGameIdAndEraNumberLessThanEqual(UUID gameId, int eraNumber);

    void deleteByGameId(UUID gameId);

    boolean existsByGameIdAndPlayerIdAndEraNumberAndRoundNumber(
            UUID gameId, UUID playerId, int eraNumber, int roundNumber);
}
