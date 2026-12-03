package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import io.github.temporalrift.read.projection.domain.model.VictoryRules;
import io.github.temporalrift.read.projection.domain.port.out.GameVictoryRulesRepository;

@Repository
@Profile("!in-memory")
class JpaGameVictoryRulesAdapter implements GameVictoryRulesRepository {

    private final GameVictoryRulesJpaRepository repository;

    JpaGameVictoryRulesAdapter(GameVictoryRulesJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<VictoryRules> findByGameId(UUID gameId) {
        return repository.findById(gameId).map(GameVictoryRulesEntity::toDomain);
    }

    @Override
    public void saveIfAbsent(VictoryRules rules) {
        if (!repository.existsById(rules.gameId())) {
            repository.save(GameVictoryRulesEntity.fromDomain(rules));
        }
    }
}
