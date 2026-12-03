package io.github.temporalrift.read.projection.domain.model;

/**
 * An exact, non-negative number of era-placement match points as published: a fraction in lowest terms. The
 * projection copies it and never computes, sums or rounds it.
 */
public record MatchPoints(int numerator, int denominator) {

    public static final MatchPoints ZERO = new MatchPoints(0, 1);

    public MatchPoints {
        if (numerator < 0) {
            throw new IllegalArgumentException("numerator must not be negative");
        }
        if (denominator < 1) {
            throw new IllegalArgumentException("denominator must be positive");
        }
    }
}
