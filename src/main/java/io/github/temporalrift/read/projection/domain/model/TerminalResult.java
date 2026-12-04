package io.github.temporalrift.read.projection.domain.model;

import java.util.List;
import java.util.UUID;

/** Authoritative terminal facts for an ended game, assembled from the owner's end-of-game publications. */
public record TerminalResult(
        UUID gameId, String endReason, List<TerminalWinner> winners, List<TerminalScore> finalScores) {

    public TerminalResult {
        winners = List.copyOf(winners);
        finalScores = List.copyOf(finalScores);
    }

    public record TerminalWinner(UUID playerId, String faction, String winType, List<String> winConditions) {

        public TerminalWinner(UUID playerId, String faction) {
            this(playerId, faction, null, null);
        }

        public TerminalWinner(UUID playerId, String faction, String winType) {
            this(playerId, faction, winType, null);
        }

        public TerminalWinner {
            winConditions = winConditions == null ? null : List.copyOf(winConditions);
        }
    }

    /** @param matchPoints the seat's final cumulative match points; null in a total race */
    public record TerminalScore(UUID playerId, String faction, int score, MatchPoints matchPoints) {

        public TerminalScore(UUID playerId, String faction, int score) {
            this(playerId, faction, score, null);
        }
    }
}
