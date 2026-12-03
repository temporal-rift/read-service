package io.github.temporalrift.read.projection.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class EraPlacementModelTest {

    private static final UUID GAME_ID = UUID.randomUUID();
    private static final UUID PLAYER_ID = UUID.randomUUID();

    @Test
    void matchPointsRejectANegativeNumeratorOrANonPositiveDenominator() {
        assertThatThrownBy(() -> new MatchPoints(-1, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MatchPoints(1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(new MatchPoints(0, 1)).isEqualTo(MatchPoints.ZERO);
    }

    @Test
    void withMatchPointsKeepsTheLatestEraAndPreservesTheRestOfTheSeat() {
        var player = new GamePlayer(PLAYER_ID, 7, true, null);

        var afterTwo = player.withMatchPoints(2, new MatchPoints(3, 1));
        var afterSameTwo = afterTwo.withMatchPoints(2, new MatchPoints(9, 1));
        var afterStaleOne = afterTwo.withMatchPoints(1, new MatchPoints(1, 1));
        var afterThree = afterTwo.withMatchPoints(3, new MatchPoints(7, 2));

        assertThat(afterTwo.matchPoints()).isEqualTo(new MatchPoints(3, 1));
        assertThat(afterTwo.matchPointsEra()).isEqualTo(2);
        assertThat(afterTwo.score()).isEqualTo(7);
        assertThat(afterSameTwo).isSameAs(afterTwo);
        assertThat(afterStaleOne).isSameAs(afterTwo);
        assertThat(afterThree.matchPoints()).isEqualTo(new MatchPoints(7, 2));
        assertThat(afterThree.matchPointsEra()).isEqualTo(3);
    }

    @Test
    void aMatchPointsEraNeedsMatchPoints() {
        assertThatThrownBy(() -> new GamePlayer(PLAYER_ID, 0, true, null, null, null, null, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void publicViewServesNoMatchPointsInATotalRace() {
        var rules = new VictoryRules(GAME_ID, VictoryRules.StandingsFormat.TOTAL, null, true, 30);
        var player = new GamePlayer(PLAYER_ID, 4, true, null).withMatchPoints(1, new MatchPoints(2, 1));

        var served = rules.publicView(player);

        assertThat(served.matchPoints()).isNull();
        assertThat(served.score()).isEqualTo(4);
    }

    @Test
    void publicViewServesZeroBeforeTheFirstStandingsAndTheStoredValueAfter() {
        var rules =
                new VictoryRules(GAME_ID, VictoryRules.StandingsFormat.ERA_PLACEMENT, List.of(3, 2, 1), false, null);
        var fresh = new GamePlayer(PLAYER_ID, 0, true, null);
        var placed = fresh.withMatchPoints(1, new MatchPoints(5, 2));

        assertThat(rules.publicView(fresh).matchPoints()).isEqualTo(MatchPoints.ZERO);
        assertThat(rules.publicView(fresh).matchPointsEra()).isNull();
        assertThat(rules.publicView(placed)).isSameAs(placed);
    }

    @Test
    void blockedAnnihilationMarksOnlyThatPlayersAnnihilateOfThatRound() {
        var blocked = new BlockedAnnihilation(GAME_ID, PLAYER_ID, 2, 1);

        assertThat(blocked.blocks(annihilate(PLAYER_ID, 2, 1))).isTrue();
        assertThat(blocked.blocks(annihilate(UUID.randomUUID(), 2, 1))).isFalse();
        assertThat(blocked.blocks(annihilate(PLAYER_ID, 2, 2))).isFalse();
        assertThat(blocked.blocks(annihilate(PLAYER_ID, 1, 1))).isFalse();
        assertThat(blocked.blocks(new PlayerSubmission(
                        GAME_ID,
                        PLAYER_ID,
                        2,
                        1,
                        PlayerSubmission.SubmissionWindow.ACTION,
                        PlayerSubmission.SubmissionChoice.SPECIAL,
                        null,
                        "MIMIC",
                        null)))
                .isFalse();
    }

    @Test
    void historyStandingsAreFirstWriteWins() {
        var first = List.of(new EraStanding(PLAYER_ID, 12, new MatchPoints(3, 1)));
        var second = List.of(new EraStanding(PLAYER_ID, 99, new MatchPoints(9, 1)));

        var history = GameHistoryProjection.empty(GAME_ID, 1);
        assertThat(history.standings()).isNull();
        var recorded = history.recordStandings(first);

        assertThat(recorded.standings()).isEqualTo(first);
        assertThat(recorded.recordStandings(second).standings()).isEqualTo(first);
    }

    private static PlayerSubmission annihilate(UUID playerId, int era, int round) {
        return new PlayerSubmission(
                GAME_ID,
                playerId,
                era,
                round,
                PlayerSubmission.SubmissionWindow.ACTION,
                PlayerSubmission.SubmissionChoice.SPECIAL,
                null,
                "ANNIHILATE",
                null);
    }

    @Test
    void victoryRulesCopyThePlacementAwards() {
        var awards = new java.util.ArrayList<>(List.of(3, 1));
        var rules = new VictoryRules(GAME_ID, VictoryRules.StandingsFormat.ERA_PLACEMENT, awards, false, null);
        awards.add(9);

        assertThat(rules.placementAwards()).containsExactly(3, 1);
    }
}
