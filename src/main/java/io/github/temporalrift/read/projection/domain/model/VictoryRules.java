package io.github.temporalrift.read.projection.domain.model;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * How one game is won, fixed for its life by its start fact and public to every participant.
 *
 * @param placementAwards present only under {@link StandingsFormat#ERA_PLACEMENT}
 * @param winScoreThreshold present only when {@code normalVictory} is true
 */
public record VictoryRules(
        UUID gameId,
        StandingsFormat standingsFormat,
        List<Integer> placementAwards,
        boolean normalVictory,
        Integer winScoreThreshold) {

    public VictoryRules {
        Objects.requireNonNull(gameId, "gameId must not be null");
        Objects.requireNonNull(standingsFormat, "standingsFormat must not be null");
        placementAwards = placementAwards == null ? null : List.copyOf(placementAwards);
    }

    public boolean isEraPlacement() {
        return standingsFormat == StandingsFormat.ERA_PLACEMENT;
    }

    /**
     * The seat's public match points: its latest cumulative value, {@link MatchPoints#ZERO} before the first standings
     * of an era-placement game, and null (absent) in a total race.
     */
    public MatchPoints matchPointsOf(GamePlayer player) {
        if (!isEraPlacement()) {
            return null;
        }
        return player.matchPoints() == null
                ? MatchPoints.ZERO
                : player.matchPoints().value();
    }

    public enum StandingsFormat {
        TOTAL,
        ERA_PLACEMENT
    }
}
