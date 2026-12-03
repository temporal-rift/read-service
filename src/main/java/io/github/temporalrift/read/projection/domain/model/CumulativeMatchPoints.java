package io.github.temporalrift.read.projection.domain.model;

import java.util.Objects;

/**
 * A seat's cumulative match points as of the latest era whose standings were consumed.
 *
 * @param throughEra the era whose standings carried {@code value}
 */
public record CumulativeMatchPoints(int throughEra, MatchPoints value) {

    public CumulativeMatchPoints {
        if (throughEra < 1) {
            throw new IllegalArgumentException("throughEra must be at least 1");
        }
        Objects.requireNonNull(value, "value must not be null");
    }

    /** Standings are cumulative, so a fact for an earlier era never replaces a later one. */
    public boolean isSupersededBy(int eraNumber) {
        return eraNumber > throughEra;
    }
}
