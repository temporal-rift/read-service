package io.github.temporalrift.read.projection.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * One participant's public state within a game. {@code faction} is null until {@code FactionRevealed};
 * {@code playerName} comes from the {@code GameStarted} roster.
 *
 * @param seatIndex zero-based position in the {@code GameStarted} roster, which lists players in seat order; null until
 *     the roster is applied. A game's players are listed in this order.
 * @param matchPoints the seat's public cumulative match points as served; null until the first standings of an
 *     era-placement game, and in a served view resolved by {@link VictoryRules#publicView(GamePlayer)}
 * @param matchPointsEra the era whose standings carried {@code matchPoints}; null while none were consumed
 */
public record GamePlayer(
        UUID playerId,
        int score,
        boolean isConnected,
        String faction,
        String playerName,
        Integer seatIndex,
        MatchPoints matchPoints,
        Integer matchPointsEra) {

    public GamePlayer {
        if (seatIndex != null && seatIndex < 0) {
            throw new IllegalArgumentException("seatIndex must not be negative");
        }
        if (matchPointsEra != null && (matchPointsEra < 1 || matchPoints == null)) {
            throw new IllegalArgumentException("matchPointsEra must be positive and requires matchPoints");
        }
    }

    public GamePlayer(
            UUID playerId, int score, boolean isConnected, String faction, String playerName, Integer seatIndex) {
        this(playerId, score, isConnected, faction, playerName, seatIndex, null, null);
    }

    public GamePlayer(UUID playerId, int score, boolean isConnected, String faction, String playerName) {
        this(playerId, score, isConnected, faction, playerName, null);
    }

    public GamePlayer(UUID playerId, int score, boolean isConnected, String faction) {
        this(playerId, score, isConnected, faction, null);
    }

    public GamePlayer withScore(int newScore) {
        return new GamePlayer(
                playerId, newScore, isConnected, faction, playerName, seatIndex, matchPoints, matchPointsEra);
    }

    public GamePlayer withConnected(boolean connected) {
        return new GamePlayer(playerId, score, connected, faction, playerName, seatIndex, matchPoints, matchPointsEra);
    }

    public GamePlayer withFaction(String newFaction) {
        return new GamePlayer(
                playerId, score, isConnected, newFaction, playerName, seatIndex, matchPoints, matchPointsEra);
    }

    public GamePlayer withPlayerName(String name) {
        return new GamePlayer(playerId, score, isConnected, faction, name, seatIndex, matchPoints, matchPointsEra);
    }

    public GamePlayer withSeatIndex(int seat) {
        return new GamePlayer(playerId, score, isConnected, faction, playerName, seat, matchPoints, matchPointsEra);
    }

    /**
     * Takes the cumulative match points of {@code eraNumber}'s standings unless the stored value already comes from a
     * later era: standings are cumulative, so an older fact never moves a seat back.
     */
    public GamePlayer withMatchPoints(int eraNumber, MatchPoints value) {
        Objects.requireNonNull(value, "match points must not be null");
        if (eraNumber < 1) {
            throw new IllegalArgumentException("standings era must be positive");
        }
        if (matchPointsEra != null && eraNumber <= matchPointsEra) {
            return this;
        }
        return new GamePlayer(playerId, score, isConnected, faction, playerName, seatIndex, value, eraNumber);
    }

    public GamePlayer withoutMatchPoints() {
        return matchPoints == null ? this : withServedMatchPoints(null);
    }

    /** The same seat showing {@code served} as its match points; the era is kept only while a value is shown. */
    GamePlayer withServedMatchPoints(MatchPoints served) {
        return new GamePlayer(
                playerId,
                score,
                isConnected,
                faction,
                playerName,
                seatIndex,
                served,
                served == null ? null : matchPointsEra);
    }
}
