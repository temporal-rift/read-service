package io.github.temporalrift.read.projection.domain.model;

import java.util.Objects;
import java.util.UUID;

/** One seat's public placement in one era, copied from that era's standings. */
public record EraStanding(UUID playerId, int eraScore, MatchPoints eraAward) {

    public EraStanding {
        Objects.requireNonNull(playerId, "playerId must not be null");
        Objects.requireNonNull(eraAward, "eraAward must not be null");
    }
}
