package io.github.temporalrift.read.projection.domain.model;

import java.util.UUID;

/**
 * One player's accepted decision; reads must always filter by the authenticated player.
 */
public record PlayerSubmission(
        UUID gameId,
        UUID playerId,
        int eraNumber,
        SubmissionWindow window,
        SubmissionChoice choice,
        SubmittedCard card,
        Targets targets) {

    public PlayerSubmission {
        if (window != SubmissionWindow.PARADOX_RESOLUTION && choice != null) {
            throw new IllegalArgumentException("Only a paradox decision can carry a card choice");
        }
        if (choice != SubmissionChoice.CARD && (card != null || targets != null)) {
            throw new IllegalArgumentException("Only a card decision can carry a card or targets");
        }
        if (choice == SubmissionChoice.CARD && card == null) {
            throw new IllegalArgumentException("A card decision requires its card");
        }
    }

    public PlayerSubmission(
            UUID gameId, UUID playerId, int eraNumber, SubmissionWindow window, SubmissionChoice choice) {
        this(gameId, playerId, eraNumber, window, choice, null, null);
    }

    public enum SubmissionWindow {
        HAND_SELECTION,
        DECLARATION,
        PARADOX_RESOLUTION
    }

    public enum SubmissionChoice {
        CARD,
        PASS
    }

    public record SubmittedCard(UUID cardInstanceId, String cardType, String grade, String disguiseCategory) {}

    public record Targets(UUID targetEventId, UUID targetOutcomeId) {
        public boolean isEmpty() {
            return targetEventId == null && targetOutcomeId == null;
        }
    }
}
