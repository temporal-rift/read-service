package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

import io.github.temporalrift.read.ReadServiceIntegrationTest;
import io.github.temporalrift.read.contract.RoundPlanContract;
import io.github.temporalrift.read.projection.domain.model.RoundPlan;
import io.github.temporalrift.read.projection.domain.model.RoundReadiness;
import io.github.temporalrift.read.projection.domain.port.out.GameProjectionRepository;
import io.github.temporalrift.read.projection.domain.port.out.RoundPlanRepository;

@ReadServiceIntegrationTest
class JpaRoundPlanAdapterContractIT extends RoundPlanContract {

    @Autowired
    RoundPlanRepository port;

    @Autowired
    GameProjectionRepository gameProjections;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate transactions;

    @Override
    protected TransactionOperations transactions() {
        return transactions;
    }

    @Override
    protected RoundPlanRepository port() {
        return port;
    }

    @Override
    protected GameProjectionRepository gameProjections() {
        return gameProjections;
    }

    @Test
    void olderProjectionCanDeleteGameRootWithoutLeavingNewTableRows() {
        var actor = UUID.randomUUID();
        inTransaction(() -> {
            port.saveReadiness(new RoundReadiness(gameId).pin(RoundReadiness.Mode.TWO_SLOT));
            port.savePlanIfAbsent(new RoundPlan(gameId, actor, 1, 1, UUID.randomUUID(), null, null, null));
        });
        jdbc.update("DELETE FROM game_projection WHERE game_id = ?", gameId);
        assertThat(inTransaction(() -> port.findReadiness(gameId))).isEmpty();
        assertThat(inTransaction(() -> port.findActorPlans(gameId, actor, 1))).isEmpty();
    }

    @Test
    void retainedReceiptsExpireWhenAnOlderProjectionUpdatesTheGameLifecycle() {
        var actor = UUID.randomUUID();
        var next = new RoundPlan(gameId, actor, 2, 1, UUID.randomUUID(), null, null, null);
        inTransaction(() -> {
            port.savePlanIfAbsent(new RoundPlan(gameId, actor, 1, 1, UUID.randomUUID(), null, null, null));
            port.savePlanIfAbsent(next);
        });
        jdbc.update("UPDATE game_projection SET era_number = 1, phase = 'ERA_END' WHERE game_id = ?", gameId);
        assertThat(inTransaction(() -> port.findActorPlans(gameId, actor, 1))).isEmpty();
        assertThat(inTransaction(() -> port.findActorPlans(gameId, actor, 2))).containsExactly(next);
        jdbc.update("UPDATE game_projection SET phase = 'GAME_ENDED' WHERE game_id = ?", gameId);
        assertThat(inTransaction(() -> port.findActorPlans(gameId, actor, 2))).isEmpty();
    }
}
