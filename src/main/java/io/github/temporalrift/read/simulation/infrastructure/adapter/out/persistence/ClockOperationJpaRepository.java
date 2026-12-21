package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface ClockOperationJpaRepository extends JpaRepository<ClockOperationEntity, UUID> {}
