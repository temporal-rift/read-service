package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface EventFenceOffsetJpaRepository extends JpaRepository<EventFenceOffsetEntity, EventFenceOffsetId> {}
