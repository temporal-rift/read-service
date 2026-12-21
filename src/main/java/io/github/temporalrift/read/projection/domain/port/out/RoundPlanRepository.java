package io.github.temporalrift.read.projection.domain.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.github.temporalrift.read.projection.domain.model.RoundPlan;
import io.github.temporalrift.read.projection.domain.model.RoundReadiness;

public interface RoundPlanRepository {
    Optional<RoundReadiness> findReadiness(UUID gameId);

    void saveReadiness(RoundReadiness readiness);

    void deleteReadiness(UUID gameId);

    List<RoundPlan> findActorPlans(UUID gameId, UUID playerId, int eraNumber);

    /** Saves the first receipt for its coordinate while the caller holds the game projection write lock. */
    boolean savePlanIfAbsent(RoundPlan plan);

    void deleteActorPlansThroughEra(UUID gameId, int eraNumber);

    void deleteActorPlans(UUID gameId);
}
