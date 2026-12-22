package io.github.temporalrift.read.projection.application.query;

import java.util.Comparator;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.temporalrift.read.projection.application.port.in.GetGameHistoryUseCase;
import io.github.temporalrift.read.projection.domain.model.GameHistoryNotFoundException;
import io.github.temporalrift.read.projection.domain.port.out.GameHistoryRepository;
import io.github.temporalrift.read.projection.domain.port.out.GameProjectionRepository;

@Service
class GetGameHistoryQueryHandler implements GetGameHistoryUseCase {

    private final GameHistoryRepository histories;

    private final GameProjectionRepository games;

    GetGameHistoryQueryHandler(GameHistoryRepository histories, GameProjectionRepository games) {
        this.histories = histories;
        this.games = games;
    }

    @Override
    @Transactional(readOnly = true)
    public Result get(UUID gameId, UUID playerId) {
        var board =
                games.objectives(gameId).filter(value -> value.rules() != null).orElse(null);
        var eras = histories.findByGameId(gameId).stream()
                .sorted(Comparator.comparingInt(history -> history.eraNumber()))
                .map(history -> new EraResult(
                        history.eraNumber(),
                        history.resolvedOutcomes(),
                        history.paradoxesCascaded(),
                        history.cascadedEvents(),
                        history.myHand(playerId),
                        board == null ? history.standings() : null,
                        board == null ? null : board.banks().get(history.eraNumber())))
                .toList();
        if (eras.isEmpty()) {
            throw new GameHistoryNotFoundException(gameId);
        }
        return new Result(gameId, eras);
    }
}
