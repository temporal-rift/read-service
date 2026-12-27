package io.github.temporalrift.read.projection.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.github.temporalrift.read.projection.domain.model.PlayerSubmission.SubmissionChoice;
import io.github.temporalrift.read.projection.domain.model.PlayerSubmission.SubmissionWindow;
import io.github.temporalrift.read.projection.domain.model.PlayerSubmission.Targets;

class PlayerSubmissionTest {

    private static final UUID GAME_ID = UUID.randomUUID();
    private static final UUID PLAYER_ID = UUID.randomUUID();

    @Test
    void onlyParadoxResolutionAcceptsACard() {
        var card = new PlayerSubmission.SubmittedCard(UUID.randomUUID(), "STABILIZE", "II", null);
        assertThatThrownBy(() -> new PlayerSubmission(
                        GAME_ID, PLAYER_ID, 1, SubmissionWindow.HAND_SELECTION, SubmissionChoice.CARD, card, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PlayerSubmission(
                        GAME_ID, PLAYER_ID, 1, SubmissionWindow.PARADOX_RESOLUTION, SubmissionChoice.PASS, card, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PlayerSubmission(
                        GAME_ID, PLAYER_ID, 1, SubmissionWindow.PARADOX_RESOLUTION, SubmissionChoice.CARD))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void onlyAnAbsentEventAndOutcomeAreEmpty() {
        assertThat(new Targets(null, null).isEmpty()).isTrue();
        assertThat(new Targets(UUID.randomUUID(), null).isEmpty()).isFalse();
        assertThat(new Targets(null, UUID.randomUUID()).isEmpty()).isFalse();
    }
}
