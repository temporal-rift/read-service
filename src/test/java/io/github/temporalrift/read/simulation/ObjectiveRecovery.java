package io.github.temporalrift.read.simulation;

import static io.github.temporalrift.read.simulation.SimulationFacts.GAME_EVENTS;
import static io.github.temporalrift.read.simulation.SimulationFacts.TIMELINE_EVENTS;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import io.github.temporalrift.read.shared.PlayerPrincipal;
import io.github.temporalrift.read.shared.infrastructure.config.PlayerAuthenticationToken;
import io.github.temporalrift.read.simulation.SimulationFacts.Fact;

final class ObjectiveRecovery {
    private final UUID game = UUID.randomUUID();
    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final UUID event = UUID.randomUUID();
    private final UUID erased = UUID.randomUUID();
    private final UUID target = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final MockMvc mvc;
    private final Consumer<Fact> deliver;

    ObjectiveRecovery(MockMvc mvc, Consumer<Fact> deliver) {
        this.mvc = mvc;
        this.deliver = deliver;
    }

    void verify() throws Exception {
        deliver.accept(Fact.of(
                GAME_EVENTS,
                "GameStarted",
                game,
                Map.of(
                        "gameId",
                        game,
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        List.of(
                                Map.of("playerId", first, "playerName", "First"),
                                Map.of("playerId", second, "playerName", "Second")),
                        "totalFactions",
                        3,
                        "deckSize",
                        30,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1))));
        var printed = Map.of(
                "eventId",
                event,
                "theme",
                "CONFLICT",
                "successorThemes",
                List.of("POLITICS", "SURVIVAL"),
                "title",
                "Carry",
                "carryOverState",
                "STALLED",
                "outcomes",
                List.of(printed(erased, 50), printed(target, 30), printed(other, 20)));
        send(GAME_EVENTS, "EventsDrawn", 2, Map.of("events", List.of(printed)));
        state(first).andExpect(status().isServiceUnavailable());
        writing("ACTIVE");
        send(
                TIMELINE_EVENTS,
                "ForesightReservationChanged",
                2,
                Map.of(
                        "playerId",
                        first,
                        "reservedEra",
                        2,
                        "catalogEventId",
                        UUID.randomUUID(),
                        "outcomeIndex",
                        1,
                        "status",
                        "ACTIVATED",
                        "boundEventId",
                        event,
                        "boundOutcomeId",
                        target));
        opening(65);
        opening(60);
        verifyOpening();
        verifyConnection();
        verifySettlement();
        writing("VOIDED");
        writing("ACTIVE");
        state(first).andExpect(jsonPath("$.myWriting").doesNotExist());
        verifyEnding();
    }

    private void verifyOpening() throws Exception {
        state(first)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.objectiveMarkRules.maxEras").value(5))
                .andExpect(jsonPath("$.activeEvents[0].theme").value("CONFLICT"))
                .andExpect(jsonPath("$.activeEvents[0].outcomes[0].openingEligible")
                        .value(false))
                .andExpect(
                        jsonPath("$.activeEvents[0].outcomes[0].openingWeight").value(0))
                .andExpect(jsonPath("$.activeEvents[0].outcomes[1].initialProbability")
                        .value(30))
                .andExpect(
                        jsonPath("$.activeEvents[0].outcomes[1].openingWeight").value(65))
                .andExpect(
                        jsonPath("$.activeEvents[0].outcomes[2].openingWeight").value(35))
                .andExpect(jsonPath("$.publicBands").doesNotExist())
                .andExpect(jsonPath("$.myWriting.outcomeId").value(target.toString()))
                .andExpect(jsonPath("$.myForesightReservation.boundEventId").value(event.toString()));
        state(second)
                .andExpect(jsonPath("$.myWriting").doesNotExist())
                .andExpect(jsonPath("$.myForesightReservation").doesNotExist());
    }

    private void verifyConnection() throws Exception {
        var connection = new HashMap<String, Object>();
        connection.put("playerId", second);
        connection.put("confirmedHistory", List.of());
        connection.put("activeLinks", List.of());
        connection.put("successorThemes", List.of());
        connection.put("openingMatchingEventIds", List.of());
        send(TIMELINE_EVENTS, "WeaverConnectionStatePublished", 2, connection);
        state(first).andExpect(jsonPath("$.weaverConnection").doesNotExist());
        var link = Map.of("eventId", UUID.randomUUID(), "outcomeId", UUID.randomUUID(), "eraNumber", 1);
        connection.put("confirmedHistory", List.of(link));
        connection.put("activeLinks", List.of(link));
        connection.put("successorThemes", List.of("CONFLICT", "ANOMALY"));
        connection.put("openingMatchingEventIds", List.of(event));
        for (var anchor : List.of(target, other)) {
            connection.put("pendingLink", Map.of("eventId", event, "outcomeId", anchor));
            send(TIMELINE_EVENTS, "WeaverConnectionStatePublished", 2, connection);
        }
        state(first)
                .andExpect(jsonPath("$.weaverConnection.pendingLink.outcomeId").value(other.toString()))
                .andExpect(jsonPath("$.weaverConnection.openingMatchingEventIds[0]")
                        .value(event.toString()))
                .andExpect(jsonPath("$.weaverConnection.confirmedHistory[0].eraNumber")
                        .value(1));
    }

    private void verifySettlement() throws Exception {
        send(
                TIMELINE_EVENTS,
                "EraResolutionCompleted",
                2,
                Map.of(
                        "actionFactEventIds",
                        List.of(),
                        "mimicCopyEventIds",
                        List.of(),
                        "chainFactEventIds",
                        List.of(),
                        "terminalResolutions",
                        List.of(Map.of(
                                "eventId",
                                event,
                                "revealIndex",
                                0,
                                "terminalState",
                                "OUTCOME_APPLIED",
                                "winningOutcomeId",
                                target)),
                        "objectiveEvaluations",
                        List.of(Map.of(
                                "playerId",
                                second,
                                "eventId",
                                event,
                                "targetOutcomeId",
                                other,
                                "qualified",
                                false,
                                "reason",
                                "NOT_LEADING"))));
        bank(2, 2);
        bank(2, 1);
        bank(1, 1);
        state(first)
                .andExpect(jsonPath("$.players[1].objectiveMarks").value(1))
                .andExpect(jsonPath("$.myObjectiveMarks").value(2))
                .andExpect(jsonPath("$.myObjectiveEvaluations").isEmpty())
                .andExpect(jsonPath("$.myObjectiveProgress").doesNotExist());
        state(second).andExpect(jsonPath("$.myObjectiveEvaluations[0].reason").value("NOT_LEADING"));
    }

    private void verifyEnding() throws Exception {
        var winners = List.of(first, second).stream()
                .map(player -> Map.of("playerId", player, "faction", faction(player)))
                .toList();
        deliver.accept(Fact.of(
                GAME_EVENTS,
                "TimelineStabilized",
                game,
                Map.of("gameId", game, "winners", winners, "losers", List.of())));
        deliver.accept(Fact.of(
                GAME_EVENTS,
                "GameEnded",
                game,
                Map.of(
                        "gameId",
                        game,
                        "endReason",
                        "TIMELINE_STABILIZED",
                        "finalScores",
                        List.of(score(first), score(second)))));
        state(first)
                .andExpect(jsonPath("$.result.winners.length()").value(2))
                .andExpect(jsonPath("$.result.finalScores[1].objectiveMarks").value(3))
                .andExpect(jsonPath("$.myObjectiveMarks").value(3));
        read(first, "history")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eras[0].objectiveMarks[0].total").value(2));
    }

    private String faction(UUID player) {
        return first.equals(player) ? "PROPHETS" : "WEAVERS";
    }

    private Map<String, Object> score(UUID player) {
        return Map.of("playerId", player, "faction", faction(player), "score", 0, "objectiveMarks", 3);
    }

    private void bank(int era, int total) {
        send(
                GAME_EVENTS,
                "ObjectiveMarksBanked",
                era,
                Map.of(
                        "marks",
                        List.of(
                                Map.of("playerId", first, "delta", 1, "total", total),
                                Map.of("playerId", second, "delta", 0, "total", 1))));
    }

    private void writing(String state) {
        send(
                TIMELINE_EVENTS,
                "ForesightWritingStateChanged",
                2,
                Map.of("playerId", first, "eventId", event, "outcomeId", target, "state", state));
    }

    private void opening(int weight) {
        send(
                TIMELINE_EVENTS,
                "EraOpeningPublished",
                2,
                Map.of(
                        "events",
                        List.of(Map.of(
                                "eventId",
                                event,
                                "outcomes",
                                List.of(outcome(erased, 0), outcome(target, weight), outcome(other, 100 - weight))))));
    }

    private static Map<String, Object> printed(UUID id, int weight) {
        return Map.of("outcomeId", id, "initialProbability", weight, "description", "Printed");
    }

    private static Map<String, Object> outcome(UUID id, int weight) {
        return Map.of("outcomeId", id, "weight", weight, "eligible", weight > 0);
    }

    private void send(String topic, String type, int era, Map<String, Object> fields) {
        var body = new HashMap<>(fields);
        body.put("gameId", game);
        body.put("eraNumber", era);
        deliver.accept(Fact.of(topic, type, game, body));
    }

    private ResultActions state(UUID actor) throws Exception {
        return read(actor, "state");
    }

    private ResultActions read(UUID actor, String endpoint) throws Exception {
        return mvc.perform(get("/api/v1/games/{gameId}/" + endpoint, game)
                .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(actor)))));
    }
}
