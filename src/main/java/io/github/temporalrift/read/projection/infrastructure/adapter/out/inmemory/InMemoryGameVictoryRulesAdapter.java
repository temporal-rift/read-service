package io.github.temporalrift.read.projection.infrastructure.adapter.out.inmemory;

import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import io.github.temporalrift.read.projection.domain.model.VictoryRules;
import io.github.temporalrift.read.projection.domain.port.out.GameVictoryRulesRepository;
import io.github.temporalrift.read.shared.inmemory.InMemoryDatabase;
import io.github.temporalrift.read.shared.inmemory.RowKey;
import io.github.temporalrift.read.shared.inmemory.Table;

@Repository
@Profile("in-memory")
class InMemoryGameVictoryRulesAdapter implements GameVictoryRulesRepository {

    private static final RowKey ROW = RowKey.of("victory-rules");

    private final Table<UUID, VictoryRules> table;

    InMemoryGameVictoryRulesAdapter(InMemoryDatabase database) {
        this.table = database.table("game_victory_rules", false);
    }

    @Override
    public Optional<VictoryRules> findByGameId(UUID gameId) {
        return table.find(gameId, ROW);
    }

    @Override
    @Transactional
    public void saveIfAbsent(VictoryRules victoryRules) {
        table.lock(victoryRules.gameId(), ROW);
        table.putIfAbsent(victoryRules.gameId(), ROW, victoryRules);
    }
}
