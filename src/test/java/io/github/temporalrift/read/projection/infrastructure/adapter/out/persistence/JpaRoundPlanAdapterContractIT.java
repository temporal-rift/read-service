package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

import io.github.temporalrift.read.ReadServiceIntegrationTest;
import io.github.temporalrift.read.contract.RoundPlanContract;
import io.github.temporalrift.read.projection.domain.model.GameProjection;
import io.github.temporalrift.read.projection.domain.model.Phase;
import io.github.temporalrift.read.projection.domain.model.RoundActionMode;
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
    void deletingTheGameRootRemovesReadinessAndPlans() {
        var actor = UUID.randomUUID();
        inTransaction(() -> {
            port.saveReadiness(new RoundReadiness(gameId));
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

    @Test
    void terminalGameDeletesReadinessButPreservesPinnedMode() {
        var actor = UUID.randomUUID();
        var state = new RoundReadiness(gameId).ready(1, 1, actor);
        inTransaction(() -> {
            gameProjections.save(gameProjections
                    .findByGameIdForUpdate(gameId)
                    .orElseThrow()
                    .pinActionMode(RoundActionMode.TWO_SLOT));
            port.saveReadiness(state);
        });
        jdbc.update("UPDATE game_projection SET era_number = 1, phase = 'GAME_ENDED' WHERE game_id = ?", gameId);
        assertThat(inTransaction(() -> port.findReadiness(gameId))).isEmpty();
        assertThat(inTransaction(() -> gameProjections.findByGameId(gameId))
                        .orElseThrow()
                        .actionMode())
                .isEqualTo(RoundActionMode.TWO_SLOT);
    }

    @Test
    void terminalJpaUpdateAndExplicitCleanupCommitTogether() {
        var actor = UUID.randomUUID();
        inTransaction(() -> {
            port.saveReadiness(new RoundReadiness(gameId).ready(1, 1, actor));
            port.savePlanIfAbsent(new RoundPlan(gameId, actor, 1, 1, UUID.randomUUID(), null, null, null));
        });
        inTransaction(() -> {
            gameProjections.findByGameIdForUpdate(gameId);
            gameProjections.save(
                    new GameProjection(gameId, 1, Phase.GAME_ENDED).pinActionMode(RoundActionMode.TWO_SLOT));
            port.deleteActorPlans(gameId);
            port.deleteReadiness(gameId);
        });
        assertThat(inTransaction(() -> gameProjections.findByGameId(gameId))
                        .orElseThrow()
                        .phase())
                .isEqualTo(Phase.GAME_ENDED);
        assertThat(inTransaction(() -> port.findReadiness(gameId))).isEmpty();
        assertThat(inTransaction(() -> port.findActorPlans(gameId, actor, 1))).isEmpty();
    }

    @Test
    void eraJpaUpdateAndExplicitCleanupCommitTogether() {
        var actor = UUID.randomUUID();
        var next = new RoundPlan(gameId, actor, 2, 1, UUID.randomUUID(), null, null, null);
        inTransaction(() -> {
            port.saveReadiness(new RoundReadiness(gameId).ready(1, 1, actor));
            port.savePlanIfAbsent(new RoundPlan(gameId, actor, 1, 1, UUID.randomUUID(), null, null, null));
            port.savePlanIfAbsent(next);
        });
        inTransaction(() -> {
            gameProjections.findByGameIdForUpdate(gameId);
            gameProjections.save(new GameProjection(gameId, 1, Phase.ERA_END));
            port.deleteActorPlansThroughEra(gameId, 1);
            port.findReadiness(gameId).ifPresent(state -> port.deleteReadiness(gameId));
        });
        assertThat(inTransaction(() -> gameProjections.findByGameId(gameId))
                        .orElseThrow()
                        .phase())
                .isEqualTo(Phase.ERA_END);
        assertThat(inTransaction(() -> port.findReadiness(gameId))).isEmpty();
        assertThat(inTransaction(() -> port.findActorPlans(gameId, actor, 1))).isEmpty();
        assertThat(inTransaction(() -> port.findActorPlans(gameId, actor, 2))).containsExactly(next);
    }

    @Test
    void readinessPreservesMultipleRoundsAcrossReload() {
        var actor = UUID.randomUUID();
        var state = new RoundReadiness(gameId).ready(1, 2, actor).ready(2, 1, actor);
        inTransaction(() -> port.saveReadiness(state));
        assertThat(inTransaction(() -> port.findReadiness(gameId))).contains(state);
    }

    @Test
    void missingRoundHistoryCannotSynthesizeReadiness() {
        jdbc.update(
                "INSERT INTO game_round_readiness (game_id, state) VALUES (?, CAST(? AS jsonb))",
                gameId,
                "{\"gameId\":\"" + gameId + "\"}");
        assertThatThrownBy(() -> inTransaction(() -> port.findReadiness(gameId)))
                .isInstanceOf(tools.jackson.core.JacksonException.class);
    }
}
