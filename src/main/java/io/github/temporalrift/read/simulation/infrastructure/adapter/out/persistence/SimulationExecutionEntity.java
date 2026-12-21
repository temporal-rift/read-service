package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import io.github.temporalrift.read.simulation.domain.execution.EntropyVersion;
import io.github.temporalrift.read.simulation.domain.execution.Execution;
import io.github.temporalrift.read.simulation.domain.execution.ExecutionContext;
import io.github.temporalrift.read.simulation.domain.execution.ExecutionScope;
import io.github.temporalrift.read.simulation.domain.execution.Seed;
import io.github.temporalrift.read.simulation.domain.execution.SimulationSeat;

@Entity
@Table(name = "simulation_execution")
class SimulationExecutionEntity {
    static final short SINGLETON_ID = 1;

    @Id
    private short id;

    @Column(name = "case_key", nullable = false)
    private UUID caseKey;

    @Column(nullable = false)
    private String seed;

    @Column(name = "entropy_version", nullable = false)
    private String entropyVersion;

    @Column(name = "manifest_digest", nullable = false)
    private String manifestDigest;

    @Column(name = "rules_digest", nullable = false)
    private String rulesDigest;

    @Column(name = "configured_logical_time", nullable = false)
    private Instant configuredLogicalTime;

    @Column(name = "logical_time", nullable = false)
    private Instant logicalTime;

    @Column(nullable = false)
    private long revision;

    @Column(name = "game_id")
    private UUID gameId;

    @Column(name = "actor_receipt_fence_captured", nullable = false)
    private boolean actorReceiptFenceCaptured;

    protected SimulationExecutionEntity() {}

    SimulationExecutionEntity(Execution execution) {
        var context = execution.context();
        id = SINGLETON_ID;
        caseKey = context.caseKey();
        seed = context.seed().decimal();
        entropyVersion = context.entropyVersion().name();
        manifestDigest = context.manifestDigest();
        rulesDigest = context.rulesDigest();
        configuredLogicalTime = context.logicalTime();
        gameId = execution.gameId();
        actorReceiptFenceCaptured = true;
        updateClock(execution);
    }

    Execution toDomain(List<SimulationSeat> seats) {
        var context = new ExecutionContext(
                caseKey,
                new Seed(seed),
                EntropyVersion.valueOf(entropyVersion),
                manifestDigest,
                rulesDigest,
                configuredLogicalTime,
                seats);
        return new Execution(context, revision, logicalTime, gameId);
    }

    ExecutionScope toScope() {
        return new ExecutionScope(caseKey, gameId, actorReceiptFenceCaptured);
    }

    void updateClock(Execution execution) {
        logicalTime = execution.logicalTime();
        revision = execution.revision();
    }

    void bindGame(UUID expectedCaseKey, UUID hostedGameId) {
        if (caseKey.equals(expectedCaseKey) && gameId == null) {
            gameId = hostedGameId;
        }
    }
}
