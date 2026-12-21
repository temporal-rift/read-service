package io.github.temporalrift.read.contract;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.temporalrift.read.projection.domain.model.RoundPlan;
import io.github.temporalrift.read.projection.domain.model.RoundReadiness;
import io.github.temporalrift.read.projection.domain.port.out.GameProjectionRepository;
import io.github.temporalrift.read.projection.domain.port.out.RoundPlanRepository;

public abstract class RoundPlanContract extends PortContract {
    private final UUID actor = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    protected abstract RoundPlanRepository port();

    protected abstract GameProjectionRepository gameProjections();

    @BeforeEach
    void createGameAnchors() {
        inTransaction(() -> {
            gameProjections().findByGameIdForUpdate(gameId);
            gameProjections().findByGameIdForUpdate(otherGameId);
        });
    }

    @Test
    void receiptIsImmutableAndScopedByGameActorEraAndRound() {
        var first = plan(gameId, actor, 1, 1);
        var duplicate = plan(gameId, actor, 1, 1);
        var next = plan(gameId, actor, 1, 2);
        var otherActor = plan(gameId, other, 1, 1);
        var otherGame = plan(otherGameId, actor, 1, 1);
        inTransaction(() -> {
            assertThat(port().savePlanIfAbsent(first)).isTrue();
            assertThat(port().savePlanIfAbsent(duplicate)).isFalse();
            assertThat(port().savePlanIfAbsent(next)).isTrue();
            assertThat(port().savePlanIfAbsent(otherActor)).isTrue();
            assertThat(port().savePlanIfAbsent(otherGame)).isTrue();
        });
        assertThat(inTransaction(() -> port().findActorPlans(gameId, actor, 1))).containsExactlyInAnyOrder(first, next);
        assertThat(inTransaction(() -> port().findActorPlans(gameId, other, 1))).containsExactly(otherActor);
        assertThat(inTransaction(() -> port().findActorPlans(otherGameId, actor, 1)))
                .containsExactly(otherGame);
        assertThat(inTransaction(() -> port().findActorPlans(gameId, actor, 2))).isEmpty();
    }

    @Test
    void publicReadinessCanAdvanceIndependentlyOfActorReceipts() {
        var first = new RoundReadiness(gameId).ready(1, 1, actor);
        var closed = first.close(1, 1);
        var plan = plan(gameId, actor, 1, 1);
        inTransaction(() -> port().saveReadiness(first));
        assertThat(inTransaction(() -> port().findReadiness(gameId))).contains(first);
        inTransaction(() -> {
            port().saveReadiness(closed);
            port().savePlanIfAbsent(plan);
        });
        assertThat(inTransaction(() -> port().findReadiness(gameId))).contains(closed);
        assertThat(inTransaction(() -> port().findActorPlans(gameId, actor, 1))).containsExactly(plan);
        assertThat(inTransaction(() -> port().findReadiness(otherGameId))).isEmpty();
    }

    @Test
    void eraAndGameCleanupRemoveOnlyTheIntendedPrivateReceipts() {
        var old = plan(gameId, actor, 1, 1);
        var next = plan(gameId, actor, 2, 1);
        var elsewhere = plan(otherGameId, actor, 1, 1);
        inTransaction(() -> {
            port().savePlanIfAbsent(old);
            port().savePlanIfAbsent(next);
            port().savePlanIfAbsent(elsewhere);
        });
        inTransaction(() -> port().deleteActorPlansThroughEra(gameId, 1));
        assertThat(inTransaction(() -> port().findActorPlans(gameId, actor, 1))).isEmpty();
        assertThat(inTransaction(() -> port().findActorPlans(gameId, actor, 2))).containsExactly(next);
        inTransaction(() -> port().deleteActorPlans(gameId));
        assertThat(inTransaction(() -> port().findActorPlans(gameId, actor, 2))).isEmpty();
        assertThat(inTransaction(() -> port().findActorPlans(otherGameId, actor, 1)))
                .containsExactly(elsewhere);
    }

    private RoundPlan plan(UUID game, UUID player, int era, int round) {
        return new RoundPlan(
                game,
                player,
                era,
                round,
                UUID.randomUUID(),
                new RoundPlan.Card(
                        UUID.randomUUID(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        List.of(new RoundPlan.SlotTarget(other, RoundPlan.Slot.SPECIAL)),
                        null),
                new RoundPlan.Special(RoundPlan.SpecialAction.REWEAVE, UUID.randomUUID(), UUID.randomUUID(), null),
                null);
    }
}
