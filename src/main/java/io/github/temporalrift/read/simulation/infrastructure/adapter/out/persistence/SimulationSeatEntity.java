package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import io.github.temporalrift.read.simulation.domain.execution.SimulationSeat;

@Entity
@Table(name = "simulation_seat")
class SimulationSeatEntity {
    @Id
    @Column(name = "seat_index")
    private int seatIndex;

    @Column(name = "player_id", nullable = false)
    private UUID playerId;

    @Column(nullable = false)
    private String faction;

    protected SimulationSeatEntity() {}

    SimulationSeatEntity(SimulationSeat seat) {
        seatIndex = seat.seatIndex();
        playerId = seat.playerId();
        faction = seat.faction();
    }

    SimulationSeat toDomain() {
        return new SimulationSeat(seatIndex, playerId, faction);
    }
}
