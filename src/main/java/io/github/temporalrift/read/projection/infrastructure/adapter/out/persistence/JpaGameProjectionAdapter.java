package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.read.projection.domain.model.GameProjection;
import io.github.temporalrift.read.projection.domain.model.ObjectiveBoard;
import io.github.temporalrift.read.projection.domain.model.ParadoxClosures;
import io.github.temporalrift.read.projection.domain.port.out.GameProjectionRepository;

@Repository
@Profile("!in-memory")
class JpaGameProjectionAdapter implements GameProjectionRepository {

    private final GameProjectionJpaRepository repository;

    private final ObjectMapper mapper;

    JpaGameProjectionAdapter(GameProjectionJpaRepository repository, ObjectMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<ParadoxClosures> paradoxClosures(UUID gameId) {
        return repository
                .findById(gameId)
                .map(GameProjectionEntity::paradoxClosures)
                .map(json -> mapper.readValue(json, ParadoxClosures.class));
    }

    @Override
    public void saveParadoxClosures(UUID gameId, ParadoxClosures closures) {
        repository.findById(gameId).orElseThrow().setParadoxClosures(mapper.writeValueAsString(closures));
    }

    @Override
    public Optional<ObjectiveBoard> objectives(UUID gameId) {
        return repository
                .findById(gameId)
                .map(GameProjectionEntity::objectiveBoard)
                .map(json -> mapper.readValue(json, ObjectiveBoard.class));
    }

    @Override
    public void saveObjectives(UUID gameId, ObjectiveBoard board) {
        repository.findById(gameId).orElseThrow().setObjectiveBoard(mapper.writeValueAsString(board));
    }

    @Override
    public Optional<GameProjection> findByGameId(UUID gameId) {
        return repository.findById(gameId).map(this::reconciled);
    }

    @Override
    public Optional<GameProjection> findByGameIdForUpdate(UUID gameId) {
        repository.insertAnchorIfAbsent(gameId);
        return repository.lockByGameId(gameId).map(this::reconciled);
    }

    private GameProjection reconciled(GameProjectionEntity entity) {
        var projection = entity.toDomain();
        var json = entity.paradoxClosures();
        return json == null ? projection : projection.reconcile(mapper.readValue(json, ParadoxClosures.class));
    }

    @Override
    public void save(GameProjection gameProjection) {
        var existing = repository.findById(gameProjection.gameId());
        if (existing.isPresent()) {
            var entity = existing.get();
            entity.setEraNumber(gameProjection.eraNumber());
            entity.setPhase(gameProjection.phase());
            entity.setActionMode(gameProjection.actionMode());
            entity.setPendingParadoxIds(gameProjection.pendingParadoxIds());
            entity.setAffectedEventIds(gameProjection.affectedEventIds());
            entity.setCascadedEventIds(gameProjection.cascadedEventIds());
            entity.setLastRoundSummary(gameProjection.lastRoundSummary());
            entity.setCurrentRoundNumber(gameProjection.currentRoundNumber());
            entity.setActionRoundExpiresAt(gameProjection.actionRoundExpiresAt());
            entity.setParadoxResolutionExpiresAt(gameProjection.paradoxResolutionExpiresAt());
            // Freshness marker for one game's projection only — never cross-game or cross-topic order.
            entity.setRevision(entity.getRevision() + 1);
            entity.setLastUpdatedAt(Instant.now());
        } else {
            var entity = GameProjectionEntity.fromDomain(gameProjection);
            entity.setRevision(0);
            entity.setLastUpdatedAt(Instant.now());
            repository.save(entity);
        }
    }
}
