package io.github.temporalrift.read.projection.infrastructure.adapter.out.inmemory;

import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import io.github.temporalrift.read.projection.domain.model.VictoryRules;
import io.github.temporalrift.read.projection.domain.port.out.GameVictoryRulesRepository;
import io.github.temporalrift.read.shared.inmemory.InMemoryDatabase;
import io.github.temporalrift.read.shared.inmemory.RowKey;
import io.github.temporalrift.read.shared.inmemory.Table;

@Repository
@Profile("in-memory")
class InMemoryGameVictoryRulesAdapter implements GameVictoryRulesRepository {

    private static final RowKey RULES = RowKey.of("victory-rules");

    private final Table<UUID, VictoryRules> rules;

    InMemoryGameVictoryRulesAdapter(InMemoryDatabase database) {
        this.rules = database.table("game_victory_rules", false);
    }

    @Override
    public Optional<VictoryRules> findByGameId(UUID gameId) {
        return rules.find(gameId, RULES);
    }

    @Override
    public void saveIfAbsent(VictoryRules victoryRules) {
        rules.putIfAbsent(victoryRules.gameId(), RULES, victoryRules);
    }
}
