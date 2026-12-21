package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface ClosedExecutionJpaRepository extends JpaRepository<ClosedExecutionEntity, Short> {}
