package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import io.github.temporalrift.read.simulation.domain.execution.ExecutionScope;

interface SimulationExecutionJpaRepository extends JpaRepository<SimulationExecutionEntity, Short> {
    interface ScopeProjection {
        UUID getCaseKey();

        UUID getGameId();

        boolean getActorReceiptFenceCaptured();

        default ExecutionScope toDomain() {
            return new ExecutionScope(getCaseKey(), getGameId(), getActorReceiptFenceCaptured());
        }
    }

    Optional<ScopeProjection> findScopeById(short id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<SimulationExecutionEntity> findForHandlingById(short id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SimulationExecutionEntity> findForUpdateById(short id);
}
