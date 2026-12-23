package io.github.temporalrift.read.projection.infrastructure.adapter.out.inmemory;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import io.github.temporalrift.read.projection.domain.model.GameProjection;
import io.github.temporalrift.read.projection.domain.model.ObjectiveBoard;
import io.github.temporalrift.read.projection.domain.model.ParadoxClosures;
import io.github.temporalrift.read.projection.domain.model.Phase;
import io.github.temporalrift.read.projection.domain.port.out.GameProjectionRepository;
import io.github.temporalrift.read.shared.inmemory.InMemoryDatabase;
import io.github.temporalrift.read.shared.inmemory.RowKey;
import io.github.temporalrift.read.shared.inmemory.Table;

@Repository
@Profile("in-memory")
class InMemoryGameProjectionAdapter implements GameProjectionRepository {

    private static final RowKey PROJECTION = RowKey.of("projection");

    private final Table<UUID, GameProjection> projections;
    private final Table<UUID, ParadoxClosures> closures;
    private final Table<UUID, ObjectiveBoard> objectives;

    InMemoryGameProjectionAdapter(InMemoryDatabase database) {
        this.projections = database.table("game_projection", false);
        this.closures = database.table("paradox_closures", false);
        this.objectives = database.table("objective_board", false);
    }

    @Override
    public Optional<ParadoxClosures> paradoxClosures(UUID gameId) {
        return closures.find(gameId, PROJECTION);
    }

    @Override
    public void saveParadoxClosures(UUID gameId, ParadoxClosures value) {
        closures.put(gameId, PROJECTION, value);
    }

    @Override
    public Optional<ObjectiveBoard> objectives(UUID gameId) {
        return objectives.find(gameId, PROJECTION).map(ObjectiveBoard::copy);
    }

    @Override
    public void saveObjectives(UUID gameId, ObjectiveBoard board) {
        objectives.put(gameId, PROJECTION, board.copy());
    }

    @Override
    public Optional<GameProjection> findByGameId(UUID gameId) {
        // The in-memory transaction manager has no MVCC snapshot. Hold the writers' game lock across participant reads.
        if (TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            projections.lock(gameId, PROJECTION);
        }
        return projections
                .find(gameId, PROJECTION)
                .map(view -> paradoxClosures(gameId).map(view::reconcile).orElse(view));
    }

    @Override
    public Optional<GameProjection> findByGameIdForUpdate(UUID gameId) {
        projections.lock(gameId, PROJECTION);
        projections.putIfAbsent(gameId, PROJECTION, anchor(gameId));
        return projections
                .find(gameId, PROJECTION)
                .map(view -> paradoxClosures(gameId).map(view::reconcile).orElse(view));
    }

    @Override
    public void save(GameProjection gameProjection) {
        var gameId = gameProjection.gameId();
        var saved = projections
                .find(gameId, PROJECTION)
                .map(existing -> withFreshness(gameProjection, existing.revision() + 1))
                .orElseGet(() -> withFreshness(gameProjection, 0));
        projections.put(gameId, PROJECTION, saved);
    }

    private static GameProjection anchor(UUID gameId) {
        return new GameProjection(
                gameId, 0, Phase.LOBBY, List.of(), null, null, null, null, 0, null, List.of(), List.of(), null);
    }

    private static GameProjection withFreshness(GameProjection incoming, long revision) {
        return new GameProjection(
                incoming.gameId(),
                incoming.eraNumber(),
                incoming.phase(),
                incoming.pendingParadoxIds(),
                incoming.lastRoundSummary(),
                incoming.currentRoundNumber(),
                incoming.actionRoundExpiresAt(),
                incoming.paradoxResolutionExpiresAt(),
                revision,
                Instant.now(),
                incoming.affectedEventIds(),
                incoming.cascadedEventIds(),
                incoming.actionMode());
    }
}
