package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface BlockedAnnihilationJpaRepository extends JpaRepository<BlockedAnnihilationEntity, UUID> {

    List<BlockedAnnihilationEntity> findByGameIdAndPlayerIdAndEraNumber(UUID gameId, UUID playerId, int eraNumber);

    @Transactional
    @Modifying
    @Query(value = """
                    INSERT INTO game_blocked_annihilation (id, game_id, player_id, era_number, round_number)
                    VALUES (:id, :gameId, :playerId, :eraNumber, :roundNumber)
                    ON CONFLICT (game_id, player_id, era_number, round_number) DO NOTHING
                    """, nativeQuery = true)
    void insertIfAbsent(UUID id, UUID gameId, UUID playerId, int eraNumber, int roundNumber);

    @Transactional
    void deleteByGameIdAndEraNumber(UUID gameId, int eraNumber);

    @Transactional
    void deleteByGameId(UUID gameId);
}
