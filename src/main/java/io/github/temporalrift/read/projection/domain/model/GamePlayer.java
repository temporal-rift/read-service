package io.github.temporalrift.read.projection.domain.model;

import java.util.UUID;

/**
 * One participant's public state within a game. {@code faction} is null until {@code FactionRevealed};
 * {@code playerName} comes from the {@code GameStarted} roster.
 *
 * @param seatIndex zero-based position in the {@code GameStarted} roster, which lists players in seat order; null until
 *     the roster is applied. A game's players are listed in this order.
 * @param matchPoints the seat's public cumulative match points from the latest consumed era standings; null until the
 *     first standings of an era-placement game
 */
public record GamePlayer(
        UUID playerId,
        int score,
        boolean isConnected,
        String faction,
        String playerName,
        Integer seatIndex,
        CumulativeMatchPoints matchPoints) {

    public GamePlayer {
        if (seatIndex != null && seatIndex < 0) {
            throw new IllegalArgumentException("seatIndex must not be negative");
        }
    }

    public GamePlayer(
            UUID playerId, int score, boolean isConnected, String faction, String playerName, Integer seatIndex) {
        this(playerId, score, isConnected, faction, playerName, seatIndex, null);
    }

    public GamePlayer(UUID playerId, int score, boolean isConnected, String faction, String playerName) {
        this(playerId, score, isConnected, faction, playerName, null);
    }

    public GamePlayer(UUID playerId, int score, boolean isConnected, String faction) {
        this(playerId, score, isConnected, faction, null);
    }

    public GamePlayer withScore(int newScore) {
        return new GamePlayer(playerId, newScore, isConnected, faction, playerName, seatIndex, matchPoints);
    }

    public GamePlayer withConnected(boolean connected) {
        return new GamePlayer(playerId, score, connected, faction, playerName, seatIndex, matchPoints);
    }

    public GamePlayer withFaction(String newFaction) {
        return new GamePlayer(playerId, score, isConnected, newFaction, playerName, seatIndex, matchPoints);
    }

    public GamePlayer withPlayerName(String name) {
        return new GamePlayer(playerId, score, isConnected, faction, name, seatIndex, matchPoints);
    }

    public GamePlayer withSeatIndex(int seat) {
        return new GamePlayer(playerId, score, isConnected, faction, playerName, seat, matchPoints);
    }

    /**
     * Takes the cumulative match points of {@code eraNumber}'s standings unless the stored value already comes from a
     * later era: standings are cumulative, so an older fact never moves a seat back.
     */
    public GamePlayer withMatchPoints(int eraNumber, MatchPoints value) {
        if (matchPoints != null && !matchPoints.isSupersededBy(eraNumber)) {
            return this;
        }
        return new GamePlayer(
                playerId,
                score,
                isConnected,
                faction,
                playerName,
                seatIndex,
                new CumulativeMatchPoints(eraNumber, value));
    }
}
