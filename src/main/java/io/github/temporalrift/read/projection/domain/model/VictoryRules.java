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
     * The seat as every channel serves it: its latest cumulative match points, {@link MatchPoints#ZERO} before the
     * first standings of an era-placement game, and none in a total race.
     */
    public GamePlayer publicView(GamePlayer player) {
        if (!isEraPlacement()) {
            return player.withServedMatchPoints(null);
        }
        return player.matchPoints() == null ? player.withServedMatchPoints(MatchPoints.ZERO) : player;
    }

    public enum StandingsFormat {
        TOTAL,
        ERA_PLACEMENT
    }
}
