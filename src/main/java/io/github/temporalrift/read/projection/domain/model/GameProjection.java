package io.github.temporalrift.read.projection.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Game-scoped, shared-across-players state. {@code pendingParadoxIds} is the set of
 * paradoxes still open in the game's current {@code PARADOX_RESOLUTION} phase, if any — empty otherwise.
 * {@code cascadedEventIds} is every distinct event that has cascaded in the game so far, in the order each first
 * cascaded — empty while none has. Unlike {@code affectedEventIds}, it is never cleared: it survives era
 * transitions, paradox-phase closure, and {@code GameEnded}.
 *
 * <p>{@code revision} is a monotonic freshness marker for one game's projection only — it never promises
 * global or cross-topic event order. {@code currentRoundNumber} names the open action round, or the round
 * whose close opened paradox resolution; it is null outside playable phases.
 */
public record GameProjection(
        UUID gameId,
        int eraNumber,
        Phase phase,
        List<UUID> pendingParadoxIds,
        LastRoundSummary lastRoundSummary,
        Integer currentRoundNumber,
        Instant actionRoundExpiresAt,
        Instant paradoxResolutionExpiresAt,
        long revision,
        Instant lastUpdatedAt,
        List<UUID> affectedEventIds,
        List<UUID> cascadedEventIds,
        RoundActionMode actionMode) {

    public GameProjection {
        pendingParadoxIds = List.copyOf(pendingParadoxIds);
        affectedEventIds = List.copyOf(affectedEventIds);
        cascadedEventIds = cascadedEventIds == null ? List.of() : List.copyOf(cascadedEventIds);
    }

    /** Filter a phase written by an older consumer that did not consult terminal evidence. */
    public GameProjection reconcile(ParadoxClosures closures) {
        if (phase != Phase.PARADOX_RESOLUTION) {
            return this;
        }
        var pending = closures.pending(eraNumber, pendingParadoxIds);
        return pending.equals(pendingParadoxIds) ? this : withPending(eraNumber, pending);
    }

    public GameProjection withPending(int era, List<UUID> pending) {
        boolean closed = pending.isEmpty();
        return new GameProjection(
                gameId,
                era,
                closed ? Phase.RESOLUTION : Phase.PARADOX_RESOLUTION,
                pending,
                lastRoundSummary,
                closed ? null : currentRoundNumber,
                null,
                closed ? null : paradoxResolutionExpiresAt,
                revision,
                lastUpdatedAt,
                closed ? List.of() : affectedEventIds,
                cascadedEventIds,
                actionMode);
    }

    /** Late cascade detail updates history without moving the phase or its timer. */
    public GameProjection withCascade(UUID eventId) {
        var history = new ArrayList<>(cascadedEventIds);
        history.add(eventId);
        return new GameProjection(
                gameId,
                eraNumber,
                phase,
                pendingParadoxIds,
                lastRoundSummary,
                currentRoundNumber,
                actionRoundExpiresAt,
                paradoxResolutionExpiresAt,
                revision,
                lastUpdatedAt,
                affectedEventIds,
                history,
                actionMode);
    }

    public GameProjection(UUID gameId, int eraNumber, Phase phase) {
        this(gameId, eraNumber, phase, List.of(), null, null, null, null, 0, null, List.of(), List.of(), null);
    }

    public GameProjection(UUID gameId, int eraNumber, Phase phase, List<UUID> pendingParadoxIds) {
        this(gameId, eraNumber, phase, pendingParadoxIds, null, null, null, null, 0, null, List.of(), List.of(), null);
    }

    public GameProjection(
            UUID gameId, int eraNumber, Phase phase, List<UUID> pendingParadoxIds, LastRoundSummary lastRoundSummary) {
        this(
                gameId,
                eraNumber,
                phase,
                pendingParadoxIds,
                lastRoundSummary,
                null,
                null,
                null,
                0,
                null,
                List.of(),
                List.of(),
                null);
    }

    public GameProjection(
            UUID gameId,
            int eraNumber,
            Phase phase,
            List<UUID> pendingParadoxIds,
            LastRoundSummary lastRoundSummary,
            Integer currentRoundNumber,
            Instant actionRoundExpiresAt,
            Instant paradoxResolutionExpiresAt,
            long revision,
            Instant lastUpdatedAt) {
        this(
                gameId,
                eraNumber,
                phase,
                pendingParadoxIds,
                lastRoundSummary,
                currentRoundNumber,
                actionRoundExpiresAt,
                paradoxResolutionExpiresAt,
                revision,
                lastUpdatedAt,
                List.of(),
                List.of(),
                null);
    }

    public GameProjection pinActionMode(RoundActionMode selected) {
        return actionMode == null
                ? new GameProjection(
                        gameId,
                        eraNumber,
                        phase,
                        pendingParadoxIds,
                        lastRoundSummary,
                        currentRoundNumber,
                        actionRoundExpiresAt,
                        paradoxResolutionExpiresAt,
                        revision,
                        lastUpdatedAt,
                        affectedEventIds,
                        cascadedEventIds,
                        Objects.requireNonNull(selected))
                : this;
    }
}
