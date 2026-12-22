package io.github.temporalrift.read.projection.application.port.in;

import java.util.List;
import java.util.UUID;

import io.github.temporalrift.read.projection.domain.model.CascadedEvent;
import io.github.temporalrift.read.projection.domain.model.DealtCard;
import io.github.temporalrift.read.projection.domain.model.EraStanding;
import io.github.temporalrift.read.projection.domain.model.ObjectiveBoard;
import io.github.temporalrift.read.projection.domain.model.ResolvedOutcome;

/** Retrieves the shared history for one game, scoping dealt-hand data to the requesting player. */
public interface GetGameHistoryUseCase {

    /**
     * Loads all available eras in ascending order.
     *
     * @throws io.github.temporalrift.read.projection.domain.model.GameHistoryNotFoundException when the game has no
     *     history rows
     */
    Result get(UUID gameId, UUID playerId);

    record Result(UUID gameId, List<EraResult> eras) {
        public Result {
            eras = List.copyOf(eras);
        }
    }

    /** @param standings the era's public placement standings in seat order; null when the era published none */
    record EraResult(
            int eraNumber,
            List<ResolvedOutcome> outcomes,
            int paradoxesCascaded,
            List<CascadedEvent> cascadedEvents,
            List<DealtCard> myHand,
            List<EraStanding> standings,
            List<ObjectiveBoard.Mark> marks) {
        public EraResult(
                int eraNumber,
                List<ResolvedOutcome> outcomes,
                int paradoxesCascaded,
                List<CascadedEvent> cascadedEvents,
                List<DealtCard> myHand,
                List<EraStanding> standings) {
            this(eraNumber, outcomes, paradoxesCascaded, cascadedEvents, myHand, standings, null);
        }

        public EraResult {
            marks = marks == null ? null : List.copyOf(marks);
            outcomes = List.copyOf(outcomes);
            cascadedEvents = List.copyOf(cascadedEvents);
            myHand = List.copyOf(myHand);
            standings = standings == null ? null : List.copyOf(standings);
        }

        public EraResult(
                int eraNumber,
                List<ResolvedOutcome> outcomes,
                int paradoxesCascaded,
                List<CascadedEvent> cascadedEvents,
                List<DealtCard> myHand) {
            this(eraNumber, outcomes, paradoxesCascaded, cascadedEvents, myHand, null);
        }
    }
}
