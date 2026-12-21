package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.read.projection.domain.model.RoundPlan;

@Entity
@Table(
        name = "actor_round_plan",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_actor_round_plan",
                        columnNames = {"game_id", "player_id", "era_number", "round_number"}))
class ActorRoundPlanEntity extends PlayerScopedBaseEntity {
    @Column(name = "round_number", nullable = false)
    private int roundNumber;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "plan", nullable = false, columnDefinition = "jsonb")
    private String plan;

    protected ActorRoundPlanEntity() {}

    RoundPlan toDomain(ObjectMapper mapper) {
        return mapper.readValue(plan, RoundPlan.class);
    }
}
