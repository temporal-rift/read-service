package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import io.github.temporalrift.read.simulation.domain.port.out.EventFenceRepository.PartitionOffset;

@Entity
@Table(name = "simulation_event_fence")
class EventFenceOffsetEntity {
    @EmbeddedId
    private EventFenceOffsetId id;

    @Column(name = "next_offset", nullable = false)
    private long nextOffset;

    protected EventFenceOffsetEntity() {}

    EventFenceOffsetEntity(EventFenceOffsetId id, long nextOffset) {
        this.id = id;
        this.nextOffset = nextOffset;
    }

    void advance(long capturedOffset) {
        nextOffset = Math.max(nextOffset, capturedOffset);
    }

    PartitionOffset toDomain() {
        return new PartitionOffset(id.topic(), id.partitionNumber(), nextOffset);
    }
}
