package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface GameHistoryProjectionJpaRepository extends JpaRepository<GameHistoryProjectionEntity, UUID> {

    Optional<GameHistoryProjectionEntity> findByGameIdAndEraNumber(UUID gameId, int eraNumber);

    @Modifying
    @Query(value = """
                    INSERT INTO game_history_projection (id, game_id, era_number)
                    VALUES (:id, :gameId, :eraNumber)
                    ON CONFLICT (game_id, era_number) DO NOTHING
                    """, nativeQuery = true)
    void insertEmptyIfAbsent(UUID id, UUID gameId, int eraNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from GameHistoryProjectionEntity h where h.gameId = :gameId and h.eraNumber = :eraNumber")
    Optional<GameHistoryProjectionEntity> lockByGameIdAndEraNumber(UUID gameId, int eraNumber);

    List<GameHistoryProjectionEntity> findByGameIdOrderByEraNumberAsc(UUID gameId);
}
