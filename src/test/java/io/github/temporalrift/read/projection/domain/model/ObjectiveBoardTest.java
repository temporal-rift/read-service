package io.github.temporalrift.read.projection.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class ObjectiveBoardTest {
    private final UUID game = UUID.randomUUID();
    private final UUID actor = UUID.randomUUID();
    private final UUID event = UUID.randomUUID();
    private final UUID outcome = UUID.randomUUID();
    private final ObjectiveBoard.Target target = new ObjectiveBoard.Target(event, outcome);
    private final ObjectiveBoard board = new ObjectiveBoard().pin(new ObjectiveBoard.Rules(5, 1));

    @Test
    void firstRevisionReplacesLegacyOffsetButPreservesOpeningAndChecksRawReplay() {
        var initial = new ObjectiveBoard.Connection(actor, List.of(), List.of(), List.of(), List.of(event), target);
        var update = new ObjectiveBoard.Connection(actor, List.of(), List.of(), List.of(), List.of(), target);
        board.connect(2, initial, 100L);
        board.connect(2, update, 1L, 1L);
        board.connect(2, update, 2L, 1L);
        assertThatThrownBy(() -> board.connect(2, initial, 3L, 1L)).isInstanceOf(IllegalArgumentException.class);
        assertThat(view(2).connection().matches()).containsExactly(event);
        assertThat(board.connections().get(2).offset()).isEqualTo(1L);
    }

    @Test
    void invalidRevisionsNeverEstablishAHiddenWatermark() {
        var clear = new ObjectiveBoard.Connection(actor, List.of(), List.of(), List.of(), List.of(), null);
        for (long revision : List.of(0L, -1L)) {
            assertThatThrownBy(() -> board.connect(2, clear, 1L, revision))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(board.connections()).isEmpty();
        board.connect(2, clear, 1L, 2L);
        var json = new ObjectMapper();
        var restored = json.readValue(json.writeValueAsBytes(board), ObjectiveBoard.class);
        restored.connect(
                2, new ObjectiveBoard.Connection(actor, List.of(), List.of(), List.of(), List.of(), target), 99L);
        assertThat(restored.connections().get(2).connection()).isNull();
        assertThat(restored.connections().get(2).revision()).isEqualTo(2L);
    }

    @Test
    void hiddenClearKeepsItsRevisionWithoutExposingTheActor() {
        var empty = new ObjectiveBoard.Connection(actor, List.of(), List.of(), List.of(), List.of(), null);
        var visible = new ObjectiveBoard.Connection(actor, List.of(), List.of(), List.of(), List.of(event), target);
        board.connect(2, empty, 1L, 3L);
        board.connect(2, visible, 100L, 2L);
        board.connect(2, visible, 101L);
        assertThat(view(2).connection()).isNull();
        board.connect(2, visible, 0L, 4L);
        board.connect(2, visible, 99L, 4L);
        assertThat(view(2).connection()).isEqualTo(visible);
        board.connect(2, empty, 0L, 5L);
        assertThat(view(2).connection().matches()).containsExactly(event);
        assertThat(view(2).connection().pending()).isNull();
    }

    @Test
    void timelineAheadOfSessionCannotExposeAnotherErasFacts() {
        var opening = new ObjectiveBoard.Opening(event, List.of(new ObjectiveBoard.Outcome(outcome, 65, true)));
        board.openings().put(2, List.of(opening));
        board.write(2, new ObjectiveBoard.Writing(actor, target, true));
        board.reserve(new ObjectiveBoard.Reservation(actor, 1, 2, event, 1, "RESERVED", null, null));
        board.reserve(new ObjectiveBoard.Reservation(actor, 2, 2, event, 1, "EXPIRED", null, null));
        assertThat(view(1).reservation().status()).isEqualTo("RESERVED");
        assertThat(view(1).writing()).isNull();
        assertThat(view(1).opening()).isNull();
        assertThat(view(2).opening()).containsExactly(opening);
        assertThat(view(2).writing()).isEqualTo(target);
        assertThat(view(2).reservation().status()).isEqualTo("EXPIRED");
        assertThat(view(2).reservation().boundEventId()).isNull();
        assertThat(view(3).reservation()).isNull();
        assertThat(view(3).writing()).isNull();
        assertThat(view(3).opening()).isNull();
    }

    @Test
    void olderAnchorCannotReplaceLatestMovementOrFrozenMatches() {
        var initial = new ObjectiveBoard.Connection(actor, List.of(), List.of(), List.of(), List.of(event), target);
        var moved = new ObjectiveBoard.Target(event, UUID.randomUUID());
        board.connect(2, initial, 8L);
        board.connect(2, new ObjectiveBoard.Connection(actor, List.of(), List.of(), List.of(), List.of(), moved), 10L);
        board.connect(2, initial, 9L);
        assertThat(view(2).connection().pending()).isEqualTo(moved);
        assertThat(view(2).connection().matches()).containsExactly(event);
        assertThat(view(3).connection()).isNull();
    }

    @Test
    void voidBeforeActivationWinsAndLegacyHasNoObjectiveView() {
        board.write(2, new ObjectiveBoard.Writing(actor, target, false));
        board.write(2, new ObjectiveBoard.Writing(actor, target, true));
        assertThat(view(2).writing()).isNull();
        assertThat(new ObjectiveBoard().view(new GameProjection(game, 2, Phase.ACTION_ROUND_1), actor))
                .isNull();
    }

    private ObjectiveBoard.View view(int era) {
        return board.view(new GameProjection(game, era, Phase.ACTION_ROUND_1), actor);
    }
}
