package io.github.temporalrift.read.projection.infrastructure.adapter.in.rest;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import io.github.temporalrift.read.projection.domain.model.ObjectiveBoard;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.ActiveEvent;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.ConfirmedConnection;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.EraObjectiveEvaluation;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.EventTheme;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.ForesightReservationState;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.ObjectiveMarkRules;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.OutcomeTarget;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.PlayerGameStateResponse;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.WeaverConnection;

final class ObjectiveResponseMapper {
    private ObjectiveResponseMapper() {}

    static void apply(PlayerGameStateResponse response, ObjectiveBoard.View view) {
        response.setMyObjectiveEvaluations(null);
        response.getActiveEvents().forEach(event -> event.setSuccessorThemes(null));
        if (view == null) {
            return;
        }
        response.setObjectiveMarkRules(
                new ObjectiveMarkRules(view.rules().maxEras(), view.rules().maxMarksPerEra()));
        response.setMyObjectiveMarks(view.mine());
        response.getPlayers()
                .forEach(player -> player.setObjectiveMarks(view.totals().get(player.getPlayerId())));
        if (response.getResult() != null) {
            response.getResult()
                    .getFinalScores()
                    .forEach(score -> score.setObjectiveMarks(view.totals().get(score.getPlayerId())));
        }
        response.getActiveEvents().forEach(event -> opening(event, view));
        if (view.connection() != null) {
            var connection = view.connection();
            response.setWeaverConnection(new WeaverConnection(
                            response.getGameId(),
                            response.getEraNumber(),
                            connection.playerId(),
                            links(connection.history()),
                            links(connection.active()),
                            themes(connection.successors()),
                            new LinkedHashSet<>(connection.matches()))
                    .pendingLink(target(connection.pending())));
        }
        response.setMyWriting(target(view.writing()));
        if (view.reservation() != null) {
            var value = view.reservation();
            response.setMyForesightReservation(new ForesightReservationState(
                            response.getGameId(),
                            value.eraNumber(),
                            value.playerId(),
                            value.reservedEra(),
                            value.catalogEventId(),
                            value.outcomeIndex(),
                            ForesightReservationState.StatusEnum.valueOf(value.status()))
                    .boundEventId(value.boundEventId())
                    .boundOutcomeId(value.boundOutcomeId()));
        }
        response.setMyObjectiveEvaluations(view.evaluations().stream()
                .map(value -> new EraObjectiveEvaluation(
                                value.eraNumber(),
                                value.playerId(),
                                value.eventId(),
                                value.qualified(),
                                EraObjectiveEvaluation.ReasonEnum.valueOf(value.reason()))
                        .targetOutcomeId(value.targetOutcomeId()))
                .toList());
    }

    private static void opening(ActiveEvent event, ObjectiveBoard.View view) {
        view.printed().stream()
                .filter(card -> card.eventId().equals(event.getEventId()))
                .findFirst()
                .ifPresent(card -> {
                    event.setTheme(EventTheme.valueOf(card.theme()));
                    event.setSuccessorThemes(themes(card.successors()));
                });
        if (view.opening() == null) {
            return;
        }
        view.opening().stream()
                .filter(item -> item.eventId().equals(event.getEventId()))
                .findFirst()
                .ifPresent(item -> event.getOutcomes()
                        .forEach(outcome -> item.outcomes().stream()
                                .filter(value -> value.outcomeId().equals(outcome.getOutcomeId()))
                                .findFirst()
                                .ifPresent(value ->
                                        outcome.openingWeight(value.weight()).openingEligible(value.eligible()))));
    }

    private static List<ConfirmedConnection> links(List<ObjectiveBoard.Link> links) {
        return links.stream()
                .map(link -> new ConfirmedConnection(link.eventId(), link.outcomeId(), link.eraNumber()))
                .toList();
    }

    private static Set<EventTheme> themes(List<String> names) {
        return new LinkedHashSet<>(names.stream().map(EventTheme::valueOf).toList());
    }

    private static OutcomeTarget target(ObjectiveBoard.Target value) {
        return value == null ? null : new OutcomeTarget(value.eventId(), value.outcomeId());
    }
}
