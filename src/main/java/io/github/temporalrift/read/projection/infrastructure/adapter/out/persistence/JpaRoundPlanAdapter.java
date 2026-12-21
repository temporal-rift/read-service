package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.read.projection.domain.model.RoundPlan;
import io.github.temporalrift.read.projection.domain.model.RoundReadiness;
import io.github.temporalrift.read.projection.domain.port.out.RoundPlanRepository;

@Repository
@Profile("!in-memory")
class JpaRoundPlanAdapter implements RoundPlanRepository {
    private final RoundReadinessJpaRepository readiness;
    private final ActorRoundPlanJpaRepository plans;
    private final ObjectMapper mapper;

    JpaRoundPlanAdapter(RoundReadinessJpaRepository readiness, ActorRoundPlanJpaRepository plans, ObjectMapper mapper) {
        this.readiness = readiness;
        this.plans = plans;
        this.mapper = mapper;
    }

    @Override
    public Optional<RoundReadiness> findReadiness(UUID gameId) {
        return readiness.findById(gameId).map(entity -> entity.toDomain(mapper));
    }

    @Override
    public void saveReadiness(RoundReadiness state) {
        readiness.save(new RoundReadinessEntity(state, mapper));
    }

    @Override
    public void deleteReadiness(UUID gameId) {
        readiness.deleteById(gameId);
    }

    @Override
    public List<RoundPlan> findActorPlans(UUID gameId, UUID playerId, int eraNumber) {
        return plans.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, eraNumber).stream()
                .map(entity -> entity.toDomain(mapper))
                .toList();
    }

    @Override
    public boolean savePlanIfAbsent(RoundPlan plan) {
        if (plans.existsByGameIdAndPlayerIdAndEraNumberAndRoundNumber(
                plan.gameId(), plan.playerId(), plan.eraNumber(), plan.roundNumber())) {
            return false;
        }
        plans.save(new ActorRoundPlanEntity(UUID.randomUUID(), plan, mapper));
        return true;
    }

    @Override
    public void deleteActorPlansThroughEra(UUID gameId, int eraNumber) {
        plans.deleteByGameIdAndEraNumberLessThanEqual(gameId, eraNumber);
    }

    @Override
    public void deleteActorPlans(UUID gameId) {
        plans.deleteByGameId(gameId);
    }
}
