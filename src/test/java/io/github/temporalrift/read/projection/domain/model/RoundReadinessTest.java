package io.github.temporalrift.read.projection.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class RoundReadinessTest {
    @Test
    void gameModeRemainsPinned() {
        var game =
                new GameProjection(UUID.randomUUID(), 1, Phase.ACTION_ROUND_1).pinActionMode(RoundActionMode.TWO_SLOT);
        assertThat(game.actionMode()).isEqualTo(RoundActionMode.TWO_SLOT);
        assertThat(game.pinActionMode(RoundActionMode.TWO_SLOT)).isSameAs(game);
    }

    @Test
    void closeAndNewCoordinatesFenceDelayedOrDuplicateReadyFacts() {
        var gameId = UUID.randomUUID();
        var actor = UUID.randomUUID();
        var another = UUID.randomUUID();
        var ready = new RoundReadiness(gameId).ready(1, 1, actor);
        assertThat(ready.ready(1, 1, actor)).isSameAs(ready);
        var closed = ready.close(1, 1);
        assertThat(closed.ready(1, 1, another)).isSameAs(closed);
        var next = closed.ready(1, 2, another);
        assertThat(next.ready(1, 1, actor)).isSameAs(next);
        assertThat(next.close(1, 1)).isSameAs(next);
        assertThat(next.readyPlayerIdsFor(1, 2)).containsExactly(another);
        assertThat(next.closedFor(1, 1)).isTrue();
    }

    @Test
    void futureFactsDoNotCloseOrReplaceAnEarlierCoordinate() {
        var gameId = UUID.randomUUID();
        var actor = UUID.randomUUID();
        var other = UUID.randomUUID();
        var readiness =
                new RoundReadiness(gameId).ready(1, 3, actor).ready(2, 1, other).close(2, 1);
        assertThat(readiness.closedFor(1, 3)).isFalse();
        assertThat(readiness.readyPlayerIdsFor(1, 3)).containsExactly(actor);
        assertThat(readiness.closedFor(2, 1)).isTrue();
        assertThat(readiness.close(1, 3).ready(1, 3, other).closedFor(1, 3)).isTrue();
        assertThat(readiness.forgetThroughEra(1).rounds()).hasSize(1);
        assertThat(readiness.forgetThroughEra(1).closedFor(2, 1)).isTrue();
    }
}
