package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import io.github.temporalrift.read.projection.domain.model.MatchPoints;
import io.github.temporalrift.read.projection.domain.model.TerminalResult;

@Entity
@Table(
        name = "game_terminal_final_score",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_game_terminal_final_score_identity",
                        columnNames = {"game_id", "player_id"}))
class TerminalFinalScoreEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @Column(name = "player_id", nullable = false)
    private UUID playerId;

    @Column(name = "faction", nullable = false)
    private String faction;

    @Column(name = "score", nullable = false)
    private int score;

    @Column(name = "match_points_numerator")
    private Integer matchPointsNumerator;

    @Column(name = "match_points_denominator")
    private Integer matchPointsDenominator;

    protected TerminalFinalScoreEntity() {}

    TerminalFinalScoreEntity(UUID id, UUID gameId, TerminalResult.TerminalScore score) {
        this.id = id;
        this.gameId = gameId;
        this.playerId = score.playerId();
        updateFrom(score);
    }

    void updateFrom(TerminalResult.TerminalScore score) {
        this.faction = score.faction();
        this.score = score.score();
        this.matchPointsNumerator =
                score.matchPoints() == null ? null : score.matchPoints().numerator();
        this.matchPointsDenominator =
                score.matchPoints() == null ? null : score.matchPoints().denominator();
    }

    TerminalResult.TerminalScore toDomain() {
        return new TerminalResult.TerminalScore(
                playerId,
                faction,
                score,
                matchPointsNumerator == null ? null : new MatchPoints(matchPointsNumerator, matchPointsDenominator));
    }

    UUID getGameId() {
        return gameId;
    }

    UUID getPlayerId() {
        return playerId;
    }
}
