package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import io.github.temporalrift.read.projection.domain.model.BlockedAnnihilation;
import io.github.temporalrift.read.projection.domain.port.out.BlockedAnnihilationRepository;

@Repository
@Profile("!in-memory")
class JpaBlockedAnnihilationAdapter implements BlockedAnnihilationRepository {

    private final BlockedAnnihilationJpaRepository repository;

    JpaBlockedAnnihilationAdapter(BlockedAnnihilationJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<BlockedAnnihilation> findByGameIdAndPlayerIdAndEraNumber(UUID gameId, UUID playerId, int eraNumber) {
        return repository.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, eraNumber).stream()
                .map(BlockedAnnihilationEntity::toDomain)
                .toList();
    }

    @Override
    public void saveIfAbsent(BlockedAnnihilation blocked) {
        if (!repository.existsByGameIdAndPlayerIdAndEraNumberAndRoundNumber(
                blocked.gameId(), blocked.playerId(), blocked.eraNumber(), blocked.roundNumber())) {
            repository.save(BlockedAnnihilationEntity.fromDomain(UUID.randomUUID(), blocked));
        }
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
