package io.github.temporalrift.read.projection.domain.model;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Terminal facts can precede both the start of the phase and its game projection. */
public record ParadoxClosures(Map<Integer, Set<UUID>> resolved, Set<Integer> completed) {
    public ParadoxClosures {
        var copy = new HashMap<Integer, Set<UUID>>();
        resolved.forEach((era, ids) -> copy.put(era, Set.copyOf(ids)));
        resolved = Map.copyOf(copy);
        completed = Set.copyOf(completed);
    }

    public ParadoxClosures() {
        this(Map.of(), Set.of());
    }

    public ParadoxClosures complete(int era) {
        var closed = new HashSet<>(completed);
        closed.add(era);
        var remaining = new HashMap<>(resolved);
        remaining.remove(era);
        return new ParadoxClosures(remaining, closed);
    }

    public ParadoxClosures resolve(int era, List<UUID> ids) {
        if (completed.contains(era)) {
            return this;
        }
        var changes = new HashMap<>(resolved);
        var merged = new HashSet<>(resolved.getOrDefault(era, Set.of()));
        merged.addAll(ids);
        changes.put(era, merged);
        return new ParadoxClosures(changes, completed);
    }

    public List<UUID> pending(int era, List<UUID> ids) {
        if (completed.contains(era)) {
            return List.of();
        }
        var closed = resolved.getOrDefault(era, Set.of());
        return ids.stream().filter(id -> !closed.contains(id)).toList();
    }
}
