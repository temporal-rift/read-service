package io.github.temporalrift.read.projection.domain.port.out;

import java.util.List;
import java.util.UUID;

import io.github.temporalrift.read.projection.domain.model.BlockedAnnihilation;

/** Stores each player's own blocked Annihilates; reads must always filter by the authenticated player. */
public interface BlockedAnnihilationRepository {

    List<BlockedAnnihilation> findByGameIdAndPlayerIdAndEraNumber(UUID gameId, UUID playerId, int eraNumber);

    /** Stores the fact unless it is already stored: a redelivery changes nothing. */
    void saveIfAbsent(BlockedAnnihilation blocked);

    void deleteByGameIdAndEraNumber(UUID gameId, int eraNumber);

    void deleteByGameId(UUID gameId);
}
