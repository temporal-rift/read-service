package io.github.temporalrift.read.simulation.domain.port.out;

import java.util.List;

public interface EventFenceRepository {
    record PartitionOffset(String topic, int partition, long nextOffset) {}

    List<PartitionOffset> findOffsets();

    /** Advances the stored offsets atomically; an older capture cannot lower an existing fence. */
    void advanceOffsets(List<PartitionOffset> offsets);
}
