package io.github.temporalrift.read.projection.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class RoundReadinessTest {
    @Test
    void closeAndNewCoordinatesFenceDelayedOrDuplicateReadyFacts() {
        var gameId = UUID.randomUUID();
        var actor = UUID.randomUUID();
        var another = UUID.randomUUID();
        var ready = new RoundReadiness(gameId).pin(RoundReadiness.Mode.TWO_SLOT).ready(1, 1, actor);
        assertThat(ready.ready(1, 1, actor)).isSameAs(ready);
        var closed = ready.close(1, 1);
        assertThat(closed.ready(1, 1, another)).isSameAs(closed);
        var next = closed.ready(1, 2, another);
        assertThat(next.ready(1, 1, actor)).isSameAs(next);
        assertThat(next.close(1, 1)).isSameAs(next);
        assertThat(next.readyPlayerIds()).containsExactly(another);
        assertThat(next.supersedes(1, 1)).isTrue();
        assertThat(next.pin(RoundReadiness.Mode.SINGLE_SLOT)).isSameAs(next);
    }
}
