package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.read.projection.domain.model.RoundActionMode;
import io.github.temporalrift.read.projection.domain.model.RoundReadiness;

@Entity
@Table(name = "game_round_readiness")
class RoundReadinessEntity {
    @Id
    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "state", nullable = false, columnDefinition = "jsonb")
    private String state;

    protected RoundReadinessEntity() {}

    RoundReadinessEntity(RoundReadiness readiness, ObjectMapper mapper) {
        gameId = readiness.gameId();
        state = mapper.writeValueAsString(readiness);
    }

    RoundReadiness toDomain(ObjectMapper mapper) {
        var stored = mapper.readTree(state);
        if (stored.has("rounds")) {
            return mapper.convertValue(stored, RoundReadiness.class);
        }
        var previous = mapper.convertValue(stored, LegacyReadiness.class);
        var rounds = previous.eraNumber() < 1 || previous.roundNumber() < 1
                ? List.<RoundReadiness.RoundState>of()
                : List.of(new RoundReadiness.RoundState(
                        previous.eraNumber(), previous.roundNumber(), previous.closed(), previous.readyPlayerIds()));
        return new RoundReadiness(previous.gameId(), rounds);
    }

    private record LegacyReadiness(
            UUID gameId,
            RoundActionMode mode,
            int eraNumber,
            int roundNumber,
            boolean closed,
            List<UUID> readyPlayerIds) {}
}
