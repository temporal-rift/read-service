package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import io.github.temporalrift.read.projection.domain.model.VictoryRules;

@Entity
@Table(name = "game_victory_rules")
class GameVictoryRulesEntity {

    @Id
    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @Column(name = "standings_format", nullable = false)
    private String standingsFormat;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "placement_awards", columnDefinition = "jsonb")
    private List<Integer> placementAwards;

    @Column(name = "normal_victory", nullable = false)
    private boolean normalVictory;

    @Column(name = "win_score_threshold")
    private Integer winScoreThreshold;

    protected GameVictoryRulesEntity() {}

    VictoryRules toDomain() {
        return new VictoryRules(
                gameId,
                VictoryRules.StandingsFormat.valueOf(standingsFormat),
                placementAwards,
                normalVictory,
                winScoreThreshold);
    }
}
