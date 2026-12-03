package io.github.temporalrift.read.projection.infrastructure.adapter.in.kafka;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.EraStandingsUpdatedPayload;
import io.github.temporalrift.read.projection.domain.model.EraStanding;
import io.github.temporalrift.read.projection.domain.model.MatchPoints;

/** Validates the complete seat-ordered fact before either projection merges it. */
record EraStandingsEvent(UUID gameId, int eraNumber, List<Seat> seats) {

    static EraStandingsEvent from(EraStandingsUpdatedPayload payload) {
        var gameId = Objects.requireNonNull(payload.gameId(), "standings gameId is required");
        if (payload.eraNumber() < 1) {
            throw new IllegalArgumentException("standings eraNumber must be positive");
        }
        var playerIds = new HashSet<UUID>();
        var seats = Objects.requireNonNull(payload.standings(), "standings are required").stream()
                .map(standing -> {
                    Objects.requireNonNull(standing, "standing entry is required");
                    var playerId = Objects.requireNonNull(standing.playerId(), "standing playerId is required");
                    if (!playerIds.add(playerId)) {
                        throw new IllegalArgumentException("standings contain a repeated playerId");
                    }
                    var award = Objects.requireNonNull(standing.eraAward(), "standing eraAward is required");
                    var total = Objects.requireNonNull(standing.matchPoints(), "standing matchPoints are required");
                    return new Seat(
                            new EraStanding(
                                    playerId,
                                    standing.eraScore(),
                                    new MatchPoints(award.numerator(), award.denominator())),
                            new MatchPoints(total.numerator(), total.denominator()));
                })
                .toList();
        return new EraStandingsEvent(gameId, payload.eraNumber(), seats);
    }

    record Seat(EraStanding standing, MatchPoints cumulativePoints) {}
}
