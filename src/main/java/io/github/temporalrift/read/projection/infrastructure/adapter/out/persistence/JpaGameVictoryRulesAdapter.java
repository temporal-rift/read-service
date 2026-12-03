package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.read.projection.domain.model.VictoryRules;
import io.github.temporalrift.read.projection.domain.port.out.GameVictoryRulesRepository;

@Repository
@Profile("!in-memory")
class JpaGameVictoryRulesAdapter implements GameVictoryRulesRepository {

    private final GameVictoryRulesJpaRepository repository;
    private final ObjectMapper objectMapper;

    JpaGameVictoryRulesAdapter(GameVictoryRulesJpaRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<VictoryRules> findByGameId(UUID gameId) {
        return repository.findById(gameId).map(GameVictoryRulesEntity::toDomain);
    }

    @Override
    public void saveIfAbsent(VictoryRules rules) {
        var awards = rules.placementAwards() == null ? null : objectMapper.writeValueAsString(rules.placementAwards());
        repository.insertIfAbsent(
                rules.gameId(),
                rules.standingsFormat().name(),
                awards,
                rules.normalVictory(),
                rules.winScoreThreshold());
    }
}
