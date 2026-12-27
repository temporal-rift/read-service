package io.github.temporalrift.read.projection.domain.model;

import java.util.UUID;

/**
 * One participant's public state within a game. {@code faction} is null until {@code FactionRevealed};
 * {@code playerName} comes from the {@code GameStarted} roster.
 *
 * @param seatIndex zero-based position in the {@code GameStarted} roster, which lists players in seat order; null until
 *     the roster is applied. A game's players are listed in this order.
 */
public record GamePlayer(UUID playerId, boolean isConnected, String faction, String playerName, Integer seatIndex) {

    public GamePlayer {
        if (seatIndex != null && seatIndex < 0) {
            throw new IllegalArgumentException("seatIndex must not be negative");
        }
    }

    public GamePlayer(UUID playerId, boolean isConnected, String faction, String playerName) {
        this(playerId, isConnected, faction, playerName, null);
    }

    public GamePlayer(UUID playerId, boolean isConnected, String faction) {
        this(playerId, isConnected, faction, null);
    }

    public GamePlayer withConnected(boolean connected) {
        return new GamePlayer(playerId, connected, faction, playerName, seatIndex);
    }

    public GamePlayer withFaction(String newFaction) {
        return new GamePlayer(playerId, isConnected, newFaction, playerName, seatIndex);
    }

    public GamePlayer withPlayerName(String name) {
        return new GamePlayer(playerId, isConnected, faction, name, seatIndex);
    }

    public GamePlayer withSeatIndex(int seat) {
        return new GamePlayer(playerId, isConnected, faction, playerName, seat);
    }
}
