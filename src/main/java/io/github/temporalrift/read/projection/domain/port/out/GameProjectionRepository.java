package io.github.temporalrift.read.projection.domain.port.out;

import java.util.Optional;
import java.util.UUID;

import io.github.temporalrift.read.projection.domain.model.GameProjection;
import io.github.temporalrift.read.projection.domain.model.ObjectiveBoard;
import io.github.temporalrift.read.projection.domain.model.ParadoxClosures;

public interface GameProjectionRepository {

    Optional<GameProjection> findByGameId(UUID gameId);

    /**
     * Ensures the game-scoped anchor exists, then reads it with a lock held for the transaction. This also
     * serializes cross-topic writers that arrive before {@code GameStarted} creates the normal projection.
     */
    Optional<GameProjection> findByGameIdForUpdate(UUID gameId);

    Optional<ParadoxClosures> paradoxClosures(UUID gameId);

    void saveParadoxClosures(UUID gameId, ParadoxClosures closures);

    void save(GameProjection gameProjection);

    Optional<ObjectiveBoard> objectives(UUID gameId);

    void saveObjectives(UUID gameId, ObjectiveBoard board);
}
