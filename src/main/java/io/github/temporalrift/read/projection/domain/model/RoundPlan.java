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
            CardCategory disguiseCategory) {
        public Card {
            Objects.requireNonNull(cardInstanceId, "cardInstanceId is required");
            targetEventIds = targetEventIds == null ? null : List.copyOf(targetEventIds);
            nullifyTargets = nullifyTargets == null ? null : List.copyOf(nullifyTargets);
        }
    }

    public enum Slot {
        CARD,
        SPECIAL
    }

    public enum CardCategory {
        PROBABILITY_SHIFTER,
        INFORMATION,
        DISRUPTION,
        PARADOX
    }

    public enum SpecialAction {
        ANNIHILATE,
        CORRUPT,
        CASCADE,
        FORESIGHT,
        SEAL,
        FULFILLMENT,
        REWRITE,
        MIMIC,
        OBSCURE,
        THREAD,
        TAPESTRY,
        REWEAVE,
        RALLY,
        EXPOSE,
        MOMENTUM
    }

    public record SlotTarget(UUID playerId, Slot slot) {
        public SlotTarget {
            Objects.requireNonNull(playerId, "playerId is required");
            Objects.requireNonNull(slot, "slot is required");
        }
    }

    public record Reservation(UUID catalogEventId, int outcomeIndex) {}

    public record Special(
            SpecialAction specialAction,
            UUID targetEventId,
            UUID targetOutcomeId,
            UUID targetPlayerId,
            String foresightMode,
            Reservation reservation) {
        public Special(SpecialAction specialAction, UUID targetEventId, UUID targetOutcomeId, UUID targetPlayerId) {
            this(specialAction, targetEventId, targetOutcomeId, targetPlayerId, null, null);
        }

        public Special {
            Objects.requireNonNull(specialAction, "specialAction is required");
        }
    }

    public record Declaration(DeclarationOffer.Mode mode, UUID targetEventId, UUID targetOutcomeId) {
        public Declaration {
            Objects.requireNonNull(mode, "mode is required");
            Objects.requireNonNull(targetEventId, "targetEventId is required");
            Objects.requireNonNull(targetOutcomeId, "targetOutcomeId is required");
        }
    }

    public record View(
            boolean cardAvailable,
            boolean specialAvailable,
            UUID planId,
            Card card,
            Special special,
            Declaration declaration) {}
}
