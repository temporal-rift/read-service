package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
record EventFenceOffsetId(
        @Column(name = "topic") String topic,
        @Column(name = "partition_number") int partitionNumber) implements Serializable {}
