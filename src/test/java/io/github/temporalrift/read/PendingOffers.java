package io.github.temporalrift.read;

import java.time.Instant;
import java.util.UUID;
import java.util.stream.IntStream;

import io.github.temporalrift.read.projection.domain.model.PendingHandCard;
import io.github.temporalrift.read.projection.domain.model.PendingHandSelection;

public final class PendingOffers {
    private PendingOffers() {}

    public static PendingHandSelection offer(PendingHandCard first, int keep, Instant expiresAt) {
        var cards = IntStream.rangeClosed(1, Math.max(7, first.dealSlot()))
                .mapToObj(slot ->
                        slot == first.dealSlot() ? first : new PendingHandCard(UUID.randomUUID(), "PUSH", "I", slot))
                .toList();
        return new PendingHandSelection(cards, keep, expiresAt);
    }
}
