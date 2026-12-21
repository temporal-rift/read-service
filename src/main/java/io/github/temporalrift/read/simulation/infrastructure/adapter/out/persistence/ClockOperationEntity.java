package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import io.github.temporalrift.read.simulation.domain.execution.ClockAcknowledgement;
import io.github.temporalrift.read.simulation.domain.execution.ClockAdvance;
import io.github.temporalrift.read.simulation.domain.execution.ClockOperation;

@Entity
@Table(name = "simulation_clock_operation")
class ClockOperationEntity {
    @Id
    @Column(name = "operation_id")
    private UUID operationId;

    @Column(name = "expected_revision", nullable = false)
    private long expectedRevision;

    @Column(name = "target_time", nullable = false)
    private Instant targetTime;

    @Column(name = "applied_revision", nullable = false)
    private long appliedRevision;

    @Column(name = "logical_time", nullable = false)
    private Instant logicalTime;

    protected ClockOperationEntity() {}

    ClockOperationEntity(ClockOperation operation) {
        operationId = operation.request().operationId();
        expectedRevision = operation.request().expectedRevision();
        targetTime = operation.request().targetTime();
        appliedRevision = operation.acknowledgement().appliedRevision();
        logicalTime = operation.acknowledgement().logicalTime();
    }

    ClockOperation toDomain() {
        return new ClockOperation(
                new ClockAdvance(operationId, expectedRevision, targetTime),
                new ClockAcknowledgement(operationId, appliedRevision, logicalTime));
    }
}
