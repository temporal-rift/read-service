package io.github.temporalrift.read.projection.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Audience-safe readiness facts for each independent round coordinate. */
public record RoundReadiness(UUID gameId, List<RoundState> rounds) {
    public record RoundState(int eraNumber, int roundNumber, boolean closed, List<UUID> readyPlayerIds) {
        public RoundState {
            readyPlayerIds = List.copyOf(readyPlayerIds);
        }

        private boolean isFor(int era, int round) {
            return eraNumber == era && roundNumber == round;
        }
    }

    public RoundReadiness {
        rounds = List.copyOf(rounds);
    }

    public RoundReadiness(UUID gameId) {
        this(gameId, List.of());
    }

    public RoundReadiness ready(int era, int round, UUID playerId) {
        var current = state(era, round).orElseGet(() -> new RoundState(era, round, false, List.of()));
        if (current.closed() || current.readyPlayerIds().contains(playerId)) {
            return this;
        }
        var ids = new ArrayList<>(current.readyPlayerIds());
        ids.add(playerId);
        return withRound(new RoundState(era, round, false, ids));
    }

    public RoundReadiness close(int era, int round) {
        return closedFor(era, round) ? this : withRound(new RoundState(era, round, true, List.of()));
    }

    public boolean closedFor(int era, int round) {
        return state(era, round).map(RoundState::closed).orElse(false);
    }

    public List<UUID> readyPlayerIdsFor(int era, int round) {
        return state(era, round).map(RoundState::readyPlayerIds).orElse(List.of());
    }

    public RoundReadiness forgetThroughEra(int era) {
        return new RoundReadiness(
                gameId, rounds.stream().filter(round -> round.eraNumber() > era).toList());
    }

    private Optional<RoundState> state(int era, int round) {
        return rounds.stream().filter(value -> value.isFor(era, round)).findFirst();
    }

    private RoundReadiness withRound(RoundState state) {
        var updated = new ArrayList<>(rounds);
        updated.removeIf(round -> round.isFor(state.eraNumber(), state.roundNumber()));
        updated.add(state);
        return new RoundReadiness(gameId, updated);
    }
}
