package io.github.temporalrift.read.projection.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Only audience-safe facts are stored here. The newest coordinate fences late public messages. */
public record RoundReadiness(
        UUID gameId, Mode mode, int eraNumber, int roundNumber, boolean closed, List<UUID> readyPlayerIds) {
    public enum Mode {
        SINGLE_SLOT,
        TWO_SLOT
    }

    public RoundReadiness {
        readyPlayerIds = List.copyOf(readyPlayerIds);
    }

    public RoundReadiness(UUID gameId) {
        this(gameId, null, 0, 0, false, List.of());
    }

    public RoundReadiness pin(Mode selected) {
        return mode == null
                ? new RoundReadiness(gameId, selected, eraNumber, roundNumber, closed, readyPlayerIds)
                : this;
    }

    public RoundReadiness ready(int era, int round, UUID playerId) {
        if (older(era, round) || (isFor(era, round) && (closed || readyPlayerIds.contains(playerId)))) {
            return this;
        }
        var ids = new ArrayList<>(isFor(era, round) ? readyPlayerIds : List.<UUID>of());
        ids.add(playerId);
        return new RoundReadiness(gameId, mode, era, round, false, ids);
    }

    public RoundReadiness close(int era, int round) {
        if (older(era, round) || (isFor(era, round) && closed)) {
            return this;
        }
        return new RoundReadiness(gameId, mode, era, round, true, List.of());
    }

    public boolean isFor(int era, int round) {
        return eraNumber == era && roundNumber == round;
    }

    public boolean supersedes(int era, int round) {
        return older(era, round) || (isFor(era, round) && closed);
    }

    private boolean older(int era, int round) {
        return era < eraNumber || (era == eraNumber && round < roundNumber);
    }
}
