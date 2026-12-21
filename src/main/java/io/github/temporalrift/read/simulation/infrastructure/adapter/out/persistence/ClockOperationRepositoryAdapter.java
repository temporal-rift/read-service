package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import io.github.temporalrift.read.simulation.domain.execution.ClockOperation;
import io.github.temporalrift.read.simulation.domain.port.out.ClockOperationRepository;

@Repository
@Profile("!in-memory")
@ConditionalOnProperty(name = "game.simulation.enabled", havingValue = "true")
class ClockOperationRepositoryAdapter implements ClockOperationRepository {
    private final ClockOperationJpaRepository operations;

    ClockOperationRepositoryAdapter(ClockOperationJpaRepository operations) {
        this.operations = operations;
    }

    @Override
    public Optional<ClockOperation> find(UUID operationId) {
        return operations.findById(operationId).map(ClockOperationEntity::toDomain);
    }

    @Override
    public void save(ClockOperation operation) {
        operations.save(new ClockOperationEntity(operation));
    }

    @Override
    public void clear() {
        operations.deleteAllInBatch();
    }
}
