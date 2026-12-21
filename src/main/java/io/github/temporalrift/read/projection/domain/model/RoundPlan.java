package io.github.temporalrift.read.projection.domain.model;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** An accepted plan that belongs to exactly one participant and round. */
public record RoundPlan(
        UUID gameId,
        UUID playerId,
        int eraNumber,
        int roundNumber,
        UUID planId,
        Card card,
        Special special,
        Declaration declaration) {
    public RoundPlan {
        Objects.requireNonNull(gameId, "gameId is required");
        Objects.requireNonNull(playerId, "playerId is required");
        Objects.requireNonNull(planId, "planId is required");
        if (eraNumber < 1 || roundNumber < 1) {
            throw new IllegalArgumentException("Round plan coordinate must be positive");
        }
    }

    public record Card(
            UUID cardInstanceId,
            UUID targetEventId,
            UUID sourceOutcomeId,
            UUID targetOutcomeId,
            UUID targetPlayerId,
            List<UUID> targetEventIds,
            List<SlotTarget> nullifyTargets,
            String disguiseCategory) {
        public Card {
            Objects.requireNonNull(cardInstanceId, "cardInstanceId is required");
            targetEventIds = targetEventIds == null ? null : List.copyOf(targetEventIds);
            nullifyTargets = nullifyTargets == null ? null : List.copyOf(nullifyTargets);
        }
    }

    public record SlotTarget(UUID playerId, String slot) {}

    public record Special(String specialAction, UUID targetEventId, UUID targetOutcomeId, UUID targetPlayerId) {}

    public record Declaration(String mode, UUID targetEventId, UUID targetOutcomeId) {}

    public record View(
            boolean cardAvailable,
            boolean specialAvailable,
            UUID planId,
            Card card,
            Special special,
            Declaration declaration) {}
}
