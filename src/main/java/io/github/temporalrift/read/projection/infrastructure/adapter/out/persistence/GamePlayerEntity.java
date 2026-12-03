package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import io.github.temporalrift.read.projection.domain.model.CumulativeMatchPoints;
import io.github.temporalrift.read.projection.domain.model.GamePlayer;
import io.github.temporalrift.read.projection.domain.model.MatchPoints;

@Entity
@Table(name = "game_player")
class GamePlayerEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @Column(name = "player_id", nullable = false)
    private UUID playerId;

    @Column(name = "score", nullable = false)
    private int score;

    @Column(name = "is_connected", nullable = false)
    private boolean isConnected;

    @Column(name = "faction")
    private String faction;

    @Column(name = "player_name", length = 32)
    private String playerName;

    @Column(name = "seat_index")
    private Integer seatIndex;

    @Column(name = "match_points_era")
    private Integer matchPointsEra;

    @Column(name = "match_points_numerator")
    private Integer matchPointsNumerator;

    @Column(name = "match_points_denominator")
    private Integer matchPointsDenominator;

    protected GamePlayerEntity() {}

    private GamePlayerEntity(UUID id, UUID gameId, GamePlayer domain) {
        this.id = id;
        this.gameId = gameId;
        this.playerId = domain.playerId();
        this.score = domain.score();
        this.isConnected = domain.isConnected();
        this.faction = domain.faction();
        this.playerName = domain.playerName();
        this.seatIndex = domain.seatIndex();
        setMatchPoints(domain.matchPoints());
    }

    static GamePlayerEntity fromDomain(UUID id, UUID gameId, GamePlayer domain) {
        return new GamePlayerEntity(id, gameId, domain);
    }

    GamePlayer toDomain() {
        return new GamePlayer(
                playerId,
                score,
                isConnected,
                faction,
                playerName,
                seatIndex,
                matchPointsEra == null
                        ? null
                        : new CumulativeMatchPoints(
                                matchPointsEra, new MatchPoints(matchPointsNumerator, matchPointsDenominator)));
    }

    UUID getId() {
        return id;
    }

    UUID getGameId() {
        return gameId;
    }

    UUID getPlayerId() {
        return playerId;
    }

    void setScore(int score) {
        this.score = score;
    }

    void setConnected(boolean connected) {
        isConnected = connected;
    }

    void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    void setFaction(String faction) {
        this.faction = faction;
    }

    void setSeatIndex(Integer seatIndex) {
        this.seatIndex = seatIndex;
    }

    void setMatchPoints(CumulativeMatchPoints matchPoints) {
        this.matchPointsEra = matchPoints == null ? null : matchPoints.throughEra();
        this.matchPointsNumerator =
                matchPoints == null ? null : matchPoints.value().numerator();
        this.matchPointsDenominator =
                matchPoints == null ? null : matchPoints.value().denominator();
    }
}
