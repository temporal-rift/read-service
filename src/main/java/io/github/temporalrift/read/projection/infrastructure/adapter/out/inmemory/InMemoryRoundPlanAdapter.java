package io.github.temporalrift.read.projection.infrastructure.adapter.out.inmemory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import io.github.temporalrift.read.projection.domain.model.RoundPlan;
import io.github.temporalrift.read.projection.domain.model.RoundReadiness;
import io.github.temporalrift.read.projection.domain.port.out.RoundPlanRepository;
import io.github.temporalrift.read.shared.inmemory.InMemoryDatabase;
import io.github.temporalrift.read.shared.inmemory.RowKey;
import io.github.temporalrift.read.shared.inmemory.Table;

@Repository
@Profile("in-memory")
class InMemoryRoundPlanAdapter implements RoundPlanRepository {
    private static final RowKey READINESS_KEY = RowKey.of("readiness");
    private final Table<UUID, RoundReadiness> readiness;
    private final Table<UUID, RoundPlan> plans;

    InMemoryRoundPlanAdapter(InMemoryDatabase database) {
        readiness = database.table("game_round_readiness", false);
        plans = database.table("actor_round_plan", false);
    }

    @Override
    public Optional<RoundReadiness> findReadiness(UUID gameId) {
        return readiness.find(gameId, READINESS_KEY);
    }

    @Override
    public void saveReadiness(RoundReadiness state) {
        readiness.put(state.gameId(), READINESS_KEY, state);
    }

    @Override
    public void deleteReadiness(UUID gameId) {
        readiness.remove(gameId, READINESS_KEY);
    }

    @Override
    public List<RoundPlan> findActorPlans(UUID gameId, UUID playerId, int eraNumber) {
        return plans.list(gameId, plan -> plan.playerId().equals(playerId) && plan.eraNumber() == eraNumber);
    }

    @Override
    public boolean savePlanIfAbsent(RoundPlan plan) {
        return plans.putIfAbsent(plan.gameId(), RowKey.of(plan.playerId(), plan.eraNumber(), plan.roundNumber()), plan);
    }

    @Override
    public void deleteActorPlansThroughEra(UUID gameId, int eraNumber) {
        plans.removeIf(gameId, plan -> plan.eraNumber() <= eraNumber);
    }

    @Override
    public void deleteActorPlans(UUID gameId) {
        plans.removePartition(gameId);
    }
}
