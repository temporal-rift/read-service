package io.github.temporalrift.read.projection.domain.model;

import java.time.Instant;
import java.util.List;

/** The player's private choice of a final action hand from a dealt card pool. */
public record PendingHandSelection(List<PendingHandCard> cards, int requiredSelectionCount, Instant expiresAt) {

    public PendingHandSelection {
        cards = List.copyOf(cards);
        if (cards.size() < 5
                || cards.size() > 9
                || requiredSelectionCount < 4
                || requiredSelectionCount > 6
                || requiredSelectionCount > cards.size()) {
            throw new IllegalArgumentException("Invalid selection count for the private deal");
        }
    }
}
