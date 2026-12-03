package io.github.temporalrift.read.projection.infrastructure.adapter.in.kafka;

import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

import org.springframework.stereotype.Component;

import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.EraStandingsUpdatedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.EraEndedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.EventsDrawnPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.HandSelectedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.OutcomeAppliedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxCascadedPayload;
import io.github.temporalrift.read.projection.domain.model.DealtCard;
import io.github.temporalrift.read.projection.domain.model.EraStanding;
import io.github.temporalrift.read.projection.domain.model.EventOutcome;
import io.github.temporalrift.read.projection.domain.model.GameHistoryProjection;
import io.github.temporalrift.read.projection.domain.model.HistoryEventDefinition;
import io.github.temporalrift.read.projection.domain.model.MatchPoints;
import io.github.temporalrift.read.projection.domain.port.out.GameHistoryRepository;

/** Applies the six replayable source facts to the independent game-history correlation state. */
@Component
class GameHistoryEventApplier {

    private final GameHistoryRepository histories;

    GameHistoryEventApplier(GameHistoryRepository histories) {
        this.histories = histories;
    }

    void applyEventsDrawn(EventsDrawnPayload payload) {
        var definitions = IntStream.range(0, payload.events().size())
                .mapToObj(index -> {
                    var event = payload.events().get(index);
                    return new HistoryEventDefinition(
                            event.eventId(),
                            index,
                            event.title(),
                            event.outcomes().stream()
                                    .map(outcome -> new EventOutcome(
                                            outcome.outcomeId(), outcome.description(), outcome.initialProbability()))
                                    .toList());
                })
                .toList();
        update(payload.gameId(), payload.eraNumber(), history -> history.mergeEventDefinitions(definitions));
    }

    void applyOutcomeApplied(OutcomeAppliedPayload payload) {
        update(
                payload.gameId(),
                payload.eraNumber(),
                history -> history.recordResolvedOutcome(payload.eventId(), payload.winningOutcomeId()));
    }

    void applyParadoxCascaded(ParadoxCascadedPayload payload) {
        update(payload.gameId(), payload.eraNumber(), history -> history.recordCascade(payload.affectedEventId()));
    }

    void applyEraEnded(EraEndedPayload payload) {
        update(payload.gameId(), payload.eraNumber(), history -> history.close(payload.cascadedParadoxCount()));
    }

    // Records HandSelected (the terminal five-card hand), not HandDealt (the pending seven-card offer) — history
    // must reflect what the player actually ended up with, whether they chose it or the hand-selection timer's
    // random default resolved it for them.
    void applyHandSelected(HandSelectedPayload payload) {
        var cards = payload.cards().stream()
                .map(card -> new DealtCard(
                        card.cardInstanceId(),
                        card.cardType().name(),
                        card.grade().name(),
                        card.dealSlot()))
                .toList();
        update(payload.gameId(), payload.eraNumber(), history -> history.recordDealtHand(payload.playerId(), cards));
    }

    // Copied as published: the era's public standings in seat order, each award an exact fraction.
    void applyEraStandingsUpdated(EraStandingsUpdatedPayload payload) {
        var standings = payload.standings().stream()
                .map(standing -> new EraStanding(
                        standing.playerId(),
                        standing.eraScore(),
                        new MatchPoints(
                                standing.eraAward().numerator(),
                                standing.eraAward().denominator())))
                .toList();
        update(payload.gameId(), payload.eraNumber(), history -> history.recordStandings(standings));
    }

    private void update(UUID gameId, int eraNumber, UnaryOperator<GameHistoryProjection> update) {
        var current = histories
                .findByGameIdAndEraNumber(gameId, eraNumber)
                .orElseGet(() -> GameHistoryProjection.empty(gameId, eraNumber));
        histories.save(update.apply(current));
    }
}
