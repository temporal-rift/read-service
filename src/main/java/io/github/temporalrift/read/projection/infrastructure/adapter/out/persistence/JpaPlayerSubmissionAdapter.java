package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.read.projection.domain.model.PlayerSubmission;
import io.github.temporalrift.read.projection.domain.port.out.PlayerSubmissionRepository;

@Repository
@Profile("!in-memory")
class JpaPlayerSubmissionAdapter implements PlayerSubmissionRepository {

    private final PlayerSubmissionJpaRepository repository;
    private final ObjectMapper objectMapper;

    JpaPlayerSubmissionAdapter(PlayerSubmissionJpaRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<PlayerSubmission> findByGameIdAndPlayerIdAndEraNumber(UUID gameId, UUID playerId, int eraNumber) {
        return repository
                .findByGameIdAndPlayerIdAndEraNumberOrderBySubmissionWindowAsc(gameId, playerId, eraNumber)
                .stream()
                .map(entity -> entity.toDomain(objectMapper))
                .toList();
    }

    @Override
    public List<UUID> findSubmittedPlayerIds(UUID gameId, int eraNumber, PlayerSubmission.SubmissionWindow window) {
        return repository.findSubmittedPlayerIds(gameId, eraNumber, window.name());
    }

    @Override
    public void upsert(PlayerSubmission submission) {
        repository
                .findByGameIdAndPlayerIdAndEraNumberAndSubmissionWindow(
                        submission.gameId(),
                        submission.playerId(),
                        submission.eraNumber(),
                        submission.window().name())
                .ifPresentOrElse(
                        existing -> existing.updateFrom(submission, objectMapper),
                        () -> repository.save(
                                PlayerSubmissionEntity.fromDomain(UUID.randomUUID(), submission, objectMapper)));
    }

    @Override
    public void deleteByGameIdAndEraNumber(UUID gameId, int eraNumber) {
        repository.deleteByGameIdAndEraNumber(gameId, eraNumber);
    }

    @Override
    public void deleteByGameId(UUID gameId) {
        repository.deleteByGameId(gameId);
    }
}
