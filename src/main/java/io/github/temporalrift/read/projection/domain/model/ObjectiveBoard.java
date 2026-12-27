package io.github.temporalrift.read.projection.domain.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Detached game snapshot. Writers merge under the game lock, independently of the session's current era. */
public record ObjectiveBoard(
        Rules rules,
        Map<Integer, List<Printed>> reveals,
        Map<Integer, List<Opening>> openings,
        Map<Integer, ConnectionSnapshot> connections,
        Map<Integer, List<Reservation>> reservations,
        Map<Integer, List<Writing>> writings,
        Map<Integer, List<Evaluation>> evaluations,
        Map<Integer, List<Mark>> banks,
        Map<UUID, Integer> finalTotals) {

    public ObjectiveBoard() {
        this(
                null,
                new HashMap<>(),
                new HashMap<>(),
                new HashMap<>(),
                new HashMap<>(),
                new HashMap<>(),
                new HashMap<>(),
                new HashMap<>(),
                new HashMap<>());
    }

    public ObjectiveBoard copy() {
        return new ObjectiveBoard(
                rules,
                new HashMap<>(reveals),
                new HashMap<>(openings),
                new HashMap<>(connections),
                new HashMap<>(reservations),
                new HashMap<>(writings),
                new HashMap<>(evaluations),
                new HashMap<>(banks),
                new HashMap<>(finalTotals));
    }

    public record Rules(int maxEras, int maxMarksPerEra) {}

    public ObjectiveBoard pin(Rules edition) {
        return rules == null
                ? new ObjectiveBoard(
                        edition,
                        reveals,
                        openings,
                        connections,
                        reservations,
                        writings,
                        evaluations,
                        banks,
                        finalTotals)
                : this;
    }

    public record Printed(UUID eventId, String theme, List<String> successors) {}

    public record Outcome(UUID outcomeId, int weight, boolean eligible) {}

    public record Opening(UUID eventId, List<Outcome> outcomes) {}

    public record Target(UUID eventId, UUID outcomeId) {}

    public record Link(UUID eventId, UUID outcomeId, int eraNumber) {}

    public record Connection(
            UUID playerId,
            List<Link> history,
            List<Link> active,
            List<String> successors,
            List<UUID> matches,
            Target pending) {
        boolean empty() {
            return history.isEmpty() && active.isEmpty() && pending == null;
        }

        Connection withMatches(List<UUID> frozen) {
            return new Connection(playerId, history, active, successors, frozen, pending);
        }
    }

    public record ConnectionSnapshot(Connection connection, Long offset, Long revision, List<UUID> receivedMatches) {
        void verifyReplay(Connection incoming) {
            var expected = receivedMatches == null && connection != null ? connection.matches() : receivedMatches;
            if (expected != null && !expected.equals(incoming.matches())) {
                throw new IllegalArgumentException("Conflicting opening matches at the same revision");
            }
            if (connection == null
                    ? !incoming.empty()
                    : !connection.equals(incoming.withMatches(connection.matches()))) {
                throw new IllegalArgumentException("Conflicting connection revision");
            }
        }

        boolean rejects(Long incomingOffset, Long incomingRevision) {
            if (revision != null) {
                return incomingRevision == null || incomingRevision < revision;
            }
            return incomingRevision == null && offset != null && (incomingOffset == null || incomingOffset <= offset);
        }
    }

    public record Reservation(
            UUID playerId,
            int eraNumber,
            int reservedEra,
            UUID catalogEventId,
            int outcomeIndex,
            String status,
            UUID boundEventId,
            UUID boundOutcomeId) {}

    public record Writing(UUID playerId, Target target, boolean active) {}

    public record Evaluation(
            int eraNumber, UUID playerId, UUID eventId, UUID targetOutcomeId, boolean qualified, String reason) {}

    public record Mark(UUID playerId, int delta, int total) {}

    public void connect(int era, Connection next, Long offset) {
        connect(era, next, offset, null);
    }

    public void connect(int era, Connection next, Long offset, Long revision) {
        if (revision != null && revision < 1) {
            throw new IllegalArgumentException("Connection revision must be positive");
        }
        var previous = connections.get(era);
        if (previous != null && previous.rejects(offset, revision)) {
            return;
        }
        if (previous != null && revision != null && revision.equals(previous.revision())) {
            previous.verifyReplay(next);
            return;
        }
        var prior = previous == null ? null : previous.connection();
        var visible = prior == null ? next : next.withMatches(prior.matches());
        if (prior == null && next.empty()) {
            if (revision == null) {
                return;
            }
            visible = null;
        }
        connections.put(
                era, new ConnectionSnapshot(visible, offset, revision, revision == null ? null : next.matches()));
    }

    public void reserve(Reservation next) {
        var current = reservations.getOrDefault(next.eraNumber(), List.of());
        if (current.stream().noneMatch(r -> r.playerId().equals(next.playerId()))) {
            reservations.put(next.eraNumber(), append(current, next));
        }
    }

    public void write(int era, Writing next) {
        var current = writings.getOrDefault(era, List.of());
        if (!current.contains(next)) {
            writings.put(era, append(current, next));
        }
    }

    private static <T> List<T> append(List<T> values, T value) {
        var updated = new ArrayList<>(values);
        updated.add(value);
        return List.copyOf(updated);
    }

    private Target activeWriting(int era, UUID actor) {
        var facts = writings.getOrDefault(era, List.of());
        return facts.stream()
                .filter(w -> w.playerId().equals(actor) && w.active())
                .map(Writing::target)
                .filter(target -> !facts.contains(new Writing(actor, target, false)))
                .findFirst()
                .orElse(null);
    }

    public record View(
            Rules rules,
            List<Printed> printed,
            List<Opening> opening,
            Connection connection,
            Reservation reservation,
            Target writing,
            List<Evaluation> evaluations,
            Map<UUID, Integer> totals,
            Integer mine) {
        public boolean ready(List<GameActiveEvent> active) {
            if (opening == null || opening.isEmpty() || printed.size() != opening.size()) {
                return false;
            }
            return printed.stream()
                            .map(Printed::eventId)
                            .toList()
                            .equals(opening.stream().map(Opening::eventId).toList())
                    && active.stream().allMatch(this::hasOpening);
        }

        private boolean hasOpening(GameActiveEvent event) {
            return opening.stream()
                    .anyMatch(value -> value.eventId().equals(event.eventId())
                            && value.outcomes().stream()
                                    .map(Outcome::outcomeId)
                                    .toList()
                                    .equals(event.outcomes().stream()
                                            .map(EventOutcome::outcomeId)
                                            .toList()));
        }
    }

    public View view(GameProjection game, UUID actor) {
        var era = game.eraNumber();
        if (rules == null) {
            return null;
        }
        var totals =
                banks.entrySet().stream()
                        .filter(entry -> entry.getKey() <= era)
                        .max(Map.Entry.comparingByKey())
                        .stream()
                        .flatMap(entry -> entry.getValue().stream())
                        .collect(Collectors.toMap(Mark::playerId, Mark::total));
        if (game.phase() == Phase.GAME_ENDED) {
            totals.putAll(finalTotals);
        }
        var mine = evaluations.entrySet().stream()
                .filter(entry -> entry.getKey() <= era)
                .sorted(Map.Entry.comparingByKey())
                .flatMap(entry -> entry.getValue().stream())
                .filter(value -> value.playerId().equals(actor))
                .toList();
        var reservation = reservations.getOrDefault(era, List.of()).stream()
                .filter(value -> value.playerId().equals(actor))
                .findFirst()
                .orElse(null);
        var live = !game.phase().isEraOver();
        return new View(
                rules,
                reveals.getOrDefault(era, List.of()),
                live ? openings.get(era) : null,
                connections.containsKey(era) ? connections.get(era).connection() : null,
                reservation,
                live ? activeWriting(era, actor) : null,
                mine,
                Map.copyOf(totals),
                totals.getOrDefault(actor, 0));
    }
}
