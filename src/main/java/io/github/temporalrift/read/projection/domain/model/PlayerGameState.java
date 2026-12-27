package io.github.temporalrift.read.projection.domain.model;

import java.util.List;
import java.util.UUID;

/** A single player's private state within a game — the only genuinely per-viewer data. */
public record PlayerGameState(
        UUID gameId,
        UUID playerId,
        String myFaction,
        List<HandCard> myHand,
        PendingHandSelection pendingHandSelection,
        Integer jammedEraNumber,
        Integer jammedUntilRound,
        Integer handEra) {

    public PlayerGameState {
        myHand = List.copyOf(myHand);
    }

    public PlayerGameState(UUID gameId, UUID playerId, String myFaction, List<HandCard> myHand) {
        this(gameId, playerId, myFaction, myHand, null, null, null, null);
    }

    public boolean hasHandFor(int era) {
        return handEra != null && handEra >= era;
    }

    public PendingHandSelection openSelection(GameProjection game) {
        return game.phase() == Phase.ERA_START && handEra != null && handEra == game.eraNumber()
                ? pendingHandSelection
                : null;
    }

    public PlayerGameState withoutCard(UUID cardInstanceId) {
        return new PlayerGameState(
                gameId,
                playerId,
                myFaction,
                myHand.stream()
                        .filter(card -> !card.cardInstanceId().equals(cardInstanceId))
                        .toList(),
                pendingHandSelection,
                jammedEraNumber,
                jammedUntilRound,
                handEra);
    }

    /**
     * Null once the current era no longer matches the jam's era or the current round has passed the jammed-until
     * round — no explicit clear event is needed, since this is recomputed from state the projection already tracks.
     */
    public Integer effectiveJammedUntilRound(int currentEraNumber, Phase currentPhase) {
        if (jammedUntilRound == null || jammedEraNumber == null || jammedEraNumber != currentEraNumber) {
            return null;
        }
        return currentRound(currentPhase) <= jammedUntilRound ? jammedUntilRound : null;
    }

    private static int currentRound(Phase phase) {
        return switch (phase) {
            case ACTION_ROUND_1 -> 1;
            case ACTION_ROUND_2 -> 2;
            case ACTION_ROUND_3 -> 3;
            case LOBBY, ERA_START, HAND_SELECTION -> 0;
            case PARADOX_RESOLUTION, RESOLUTION, ERA_END, GAME_ENDED -> 4;
        };
    }
}
