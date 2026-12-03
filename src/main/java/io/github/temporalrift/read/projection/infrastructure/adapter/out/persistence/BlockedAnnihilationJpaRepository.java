package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

interface BlockedAnnihilationJpaRepository extends JpaRepository<BlockedAnnihilationEntity, UUID> {

    List<BlockedAnnihilationEntity> findByGameIdAndPlayerIdAndEraNumber(UUID gameId, UUID playerId, int eraNumber);

    boolean existsByGameIdAndPlayerIdAndEraNumberAndRoundNumber(
            UUID gameId, UUID playerId, int eraNumber, int roundNumber);

    @Transactional
    void deleteByGameIdAndEraNumber(UUID gameId, int eraNumber);

    @Transactional
    void deleteByGameId(UUID gameId);
}
