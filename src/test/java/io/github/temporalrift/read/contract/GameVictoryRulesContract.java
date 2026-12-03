package io.github.temporalrift.read.contract;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.github.temporalrift.read.projection.domain.model.VictoryRules;
import io.github.temporalrift.read.projection.domain.port.out.GameVictoryRulesRepository;

public abstract class GameVictoryRulesContract extends PortContract {

    protected abstract GameVictoryRulesRepository port();

    @Test
    void eraPlacementRulesAreReadBackWithTheirAwardsInOrder() {
        var rules = new VictoryRules(
                gameId,
                VictoryRules.StandingsFormat.ERA_PLACEMENT,
                List.of(1_000_000_003, 1_000_000_002, 1_000_000_001, 1_000_000_000),
                false,
                null);

        inTransaction(() -> port().saveIfAbsent(rules));

        assertThat(inTransaction(() -> port().findByGameId(gameId))).contains(rules);
        assertThat(inTransaction(() -> port().findByGameId(UUID.randomUUID()))).isEmpty();
    }

    @Test
    void totalRaceRulesKeepTheirAwardsAbsent() {
        var rules = new VictoryRules(gameId, VictoryRules.StandingsFormat.TOTAL, null, true, 30);

        inTransaction(() -> port().saveIfAbsent(rules));

        assertThat(inTransaction(() -> port().findByGameId(gameId))).contains(rules);
    }

    @Test
    void anEmptyAwardListIsReadBackEmpty() {
        var rules = new VictoryRules(gameId, VictoryRules.StandingsFormat.ERA_PLACEMENT, List.of(), true, 20);

        inTransaction(() -> port().saveIfAbsent(rules));

        assertThat(inTransaction(() -> port().findByGameId(gameId))).contains(rules);
    }

    @Test
    void aRedeliveredStartFactKeepsTheFirstRules() {
        var first = new VictoryRules(gameId, VictoryRules.StandingsFormat.TOTAL, null, true, 30);

        inTransaction(() -> port().saveIfAbsent(first));
        inTransaction(() -> port().saveIfAbsent(
                        new VictoryRules(gameId, VictoryRules.StandingsFormat.ERA_PLACEMENT, List.of(1), false, null)));

        assertThat(inTransaction(() -> port().findByGameId(gameId))).contains(first);
    }
}
