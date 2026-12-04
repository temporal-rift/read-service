package io.github.temporalrift.read.projection.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * The caller-only fact that a chain protection blocked {@code playerId}'s Annihilate in one action round. Kept apart
 * from the submission itself so that either arrival order of the two facts gives the same result.
 */
public record BlockedAnnihilation(UUID gameId, UUID playerId, int eraNumber, int roundNumber) {

    private static final String ANNIHILATE = "ANNIHILATE";

    public BlockedAnnihilation {
        Objects.requireNonNull(gameId, "gameId must not be null");
        Objects.requireNonNull(playerId, "playerId must not be null");
    }

    /** True when {@code submission} is this player's own Annihilate of this era and round. */
    public boolean blocks(PlayerSubmission submission) {
        return submission.playerId().equals(playerId)
                && submission.eraNumber() == eraNumber
                && submission.window() == PlayerSubmission.SubmissionWindow.ACTION
                && submission.roundNumber() != null
                && submission.roundNumber() == roundNumber
                && ANNIHILATE.equals(submission.specialAction());
    }
}
