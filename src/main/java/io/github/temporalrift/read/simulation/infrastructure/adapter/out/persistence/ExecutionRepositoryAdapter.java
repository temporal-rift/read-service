package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import static io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence.SimulationExecutionEntity.SINGLETON_ID;

import java.util.Optional;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import io.github.temporalrift.read.simulation.domain.execution.Execution;
import io.github.temporalrift.read.simulation.domain.execution.ExecutionScope;
import io.github.temporalrift.read.simulation.domain.port.out.ExecutionRepository;

@Repository
@Profile("!in-memory")
@ConditionalOnProperty(name = "game.simulation.enabled", havingValue = "true")
class ExecutionRepositoryAdapter implements ExecutionRepository {
    private final SimulationExecutionJpaRepository executions;
    private final SimulationSeatJpaRepository seats;
    private final ClosedExecutionJpaRepository closedExecutions;
    private final ClosedGameJpaRepository closedGames;

    ExecutionRepositoryAdapter(
            SimulationExecutionJpaRepository executions,
            SimulationSeatJpaRepository seats,
            ClosedExecutionJpaRepository closedExecutions,
            ClosedGameJpaRepository closedGames) {
        this.executions = executions;
        this.seats = seats;
        this.closedExecutions = closedExecutions;
        this.closedGames = closedGames;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Execution> find() {
        return executions.findById(SINGLETON_ID).map(this::toDomain);
    }

    @Override
    public Optional<Execution> findWithLock() {
        return executions.findForUpdateById(SINGLETON_ID).map(this::toDomain);
    }

    @Override
    public boolean insertIfAbsent(Execution execution) {
        // A simulation lane has one instance; its control lock serializes opens and closes.
        if (executions.existsById(SINGLETON_ID)) {
            return false;
        }
        executions.save(new SimulationExecutionEntity(execution));
        seats.saveAll(execution.context().seats().stream()
                .map(SimulationSeatEntity::new)
                .toList());
        return true;
    }

    @Override
    public void update(Execution execution) {
        executions.findById(SINGLETON_ID).ifPresent(entity -> entity.updateClock(execution));
    }

    @Override
    public Optional<ExecutionScope> findScope() {
        return executions.findScopeById(SINGLETON_ID).map(SimulationExecutionJpaRepository.ScopeProjection::toDomain);
    }

    @Override
    public Optional<ExecutionScope> findScopeForHandling() {
        return executions.findForHandlingById(SINGLETON_ID).map(SimulationExecutionEntity::toScope);
    }

    @Override
    public Optional<ExecutionScope> findScopeForBinding() {
        return executions.findForUpdateById(SINGLETON_ID).map(SimulationExecutionEntity::toScope);
    }

    @Override
    public void bindGame(UUID caseKey, UUID gameId) {
        executions.findById(SINGLETON_ID).ifPresent(entity -> entity.bindGame(caseKey, gameId));
    }

    @Override
    public void close(Execution execution) {
        var caseKey = execution.context().caseKey();
        seats.deleteAllInBatch();
        executions.deleteById(SINGLETON_ID);
        closedExecutions.save(new ClosedExecutionEntity(caseKey));
        if (execution.gameId() != null) {
            closedGames.save(new ClosedGameEntity(execution.gameId(), caseKey));
        }
    }

    @Override
    public Optional<UUID> lastClosedCaseKey() {
        return closedExecutions.findById(SINGLETON_ID).map(ClosedExecutionEntity::caseKey);
    }

    @Override
    public boolean isClosedGame(UUID gameId) {
        return closedGames.existsById(gameId);
    }

    @Override
    public void forgetClosedGames(UUID caseKey) {
        closedGames.deleteByCaseKey(caseKey);
    }

    private Execution toDomain(SimulationExecutionEntity entity) {
        return entity.toDomain(seats.findAllByOrderBySeatIndexAsc().stream()
                .map(SimulationSeatEntity::toDomain)
                .toList());
    }
}
