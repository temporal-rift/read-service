package io.github.temporalrift.read.simulation.infrastructure.adapter.out.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface SimulationSeatJpaRepository extends JpaRepository<SimulationSeatEntity, Integer> {
    List<SimulationSeatEntity> findAllByOrderBySeatIndexAsc();
}
