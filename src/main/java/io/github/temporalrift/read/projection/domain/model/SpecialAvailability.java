package io.github.temporalrift.read.projection.domain.model;

import java.util.List;

/**
 * Whether one faction special can be used in a round. {@code unavailableReason} is non-null exactly when
 * {@code available} is false. Both names are the owner's opaque values, like a faction name.
 */
public record SpecialAvailability(
        String specialAction, boolean available, String unavailableReason, List<String> foresightModes) {
    public SpecialAvailability(String specialAction, boolean available, String unavailableReason) {
        this(specialAction, available, unavailableReason, null);
    }

    public SpecialAvailability {
        foresightModes = foresightModes == null ? null : List.copyOf(foresightModes);
    }
}
