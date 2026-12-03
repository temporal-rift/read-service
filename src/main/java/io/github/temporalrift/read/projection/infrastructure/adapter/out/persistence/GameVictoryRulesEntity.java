package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import io.github.temporalrift.read.projection.domain.model.VictoryRules;

@Entity
@Table(name = "game_victory_rules")
class GameVictoryRulesEntity {

    private static final String SEPARATOR = ",";

    @Id
    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @Column(name = "standings_format", nullable = false)
    private String standingsFormat;

    // The awards in place order, comma-joined; null when the format has none.
    @Column(name = "placement_awards")
    private String placementAwards;

    @Column(name = "normal_victory", nullable = false)
    private boolean normalVictory;

    @Column(name = "win_score_threshold")
    private Integer winScoreThreshold;

    protected GameVictoryRulesEntity() {}

    private GameVictoryRulesEntity(VictoryRules rules) {
        this.gameId = rules.gameId();
        this.standingsFormat = rules.standingsFormat().name();
        this.placementAwards = rules.placementAwards() == null
                ? null
                : rules.placementAwards().stream().map(String::valueOf).collect(Collectors.joining(SEPARATOR));
        this.normalVictory = rules.normalVictory();
        this.winScoreThreshold = rules.winScoreThreshold();
    }

    static GameVictoryRulesEntity fromDomain(VictoryRules rules) {
        return new GameVictoryRulesEntity(rules);
    }

    VictoryRules toDomain() {
        return new VictoryRules(
                gameId,
                VictoryRules.StandingsFormat.valueOf(standingsFormat),
                awards(),
                normalVictory,
                winScoreThreshold);
    }

    private List<Integer> awards() {
        if (placementAwards == null) {
            return null;
        }
        if (placementAwards.isEmpty()) {
            return List.of();
        }
        return Arrays.stream(placementAwards.split(SEPARATOR))
                .map(Integer::valueOf)
                .toList();
    }
}
