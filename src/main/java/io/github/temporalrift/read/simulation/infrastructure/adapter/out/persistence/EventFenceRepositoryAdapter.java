package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import io.github.temporalrift.read.simulation.domain.port.out.EventFenceRepository;

@Repository
@Profile("!in-memory")
@ConditionalOnProperty(name = "game.simulation.enabled", havingValue = "true")
class EventFenceRepositoryAdapter implements EventFenceRepository {
    private final EventFenceOffsetJpaRepository offsets;

    EventFenceRepositoryAdapter(EventFenceOffsetJpaRepository offsets) {
        this.offsets = offsets;
    }

    @Override
    public List<PartitionOffset> findOffsets() {
        return offsets.findAll().stream().map(EventFenceOffsetEntity::toDomain).toList();
    }

    @Override
    @Transactional
    public void advanceOffsets(List<PartitionOffset> captured) {
        // The control lock serializes captures in the isolated simulation lane.
        for (var offset : captured) {
            var id = new EventFenceOffsetId(offset.topic(), offset.partition());
            var entity = offsets.findById(id).orElseGet(() -> new EventFenceOffsetEntity(id, offset.nextOffset()));
            entity.advance(offset.nextOffset());
            offsets.save(entity);
        }
    }
}
