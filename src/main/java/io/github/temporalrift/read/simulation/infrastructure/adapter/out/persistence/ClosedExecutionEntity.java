package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "simulation_closed_execution")
class ClosedExecutionEntity {
    @Id
    private short id;

    @Column(name = "case_key", nullable = false)
    private UUID caseKey;

    protected ClosedExecutionEntity() {}

    ClosedExecutionEntity(UUID caseKey) {
        id = SimulationExecutionEntity.SINGLETON_ID;
        this.caseKey = caseKey;
    }

    UUID caseKey() {
        return caseKey;
    }
}
