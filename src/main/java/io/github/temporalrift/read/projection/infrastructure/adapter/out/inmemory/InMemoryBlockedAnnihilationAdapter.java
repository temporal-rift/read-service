package io.github.temporalrift.read.projection.infrastructure.adapter.out.inmemory;

import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import io.github.temporalrift.read.projection.domain.model.BlockedAnnihilation;
import io.github.temporalrift.read.projection.domain.port.out.BlockedAnnihilationRepository;
import io.github.temporalrift.read.shared.inmemory.InMemoryDatabase;
import io.github.temporalrift.read.shared.inmemory.RowKey;
import io.github.temporalrift.read.shared.inmemory.Table;

@Repository
@Profile("in-memory")
class InMemoryBlockedAnnihilationAdapter implements BlockedAnnihilationRepository {

    private final Table<UUID, BlockedAnnihilation> blocked;

    InMemoryBlockedAnnihilationAdapter(InMemoryDatabase database) {
        this.blocked = database.table("game_blocked_annihilation", false);
    }

    @Override
    public List<BlockedAnnihilation> findByGameIdAndPlayerIdAndEraNumber(UUID gameId, UUID playerId, int eraNumber) {
        return blocked.list(gameId, fact -> fact.playerId().equals(playerId) && fact.eraNumber() == eraNumber);
    }

    @Override
    @Transactional
    public void saveIfAbsent(BlockedAnnihilation fact) {
        var key = RowKey.of(fact.playerId(), fact.eraNumber(), fact.roundNumber());
        blocked.lock(fact.gameId(), key);
        blocked.putIfAbsent(fact.gameId(), key, fact);
    }

    @Override
    public void deleteByGameIdAndEraNumber(UUID gameId, int eraNumber) {
        blocked.removeIf(gameId, fact -> fact.eraNumber() == eraNumber);
    }

    @Override
    public void deleteByGameId(UUID gameId) {
        blocked.removePartition(gameId);
    }
}
