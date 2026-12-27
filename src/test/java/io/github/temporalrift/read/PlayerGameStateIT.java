package io.github.temporalrift.read;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.JsonKafkaHeaderMapper;
import org.springframework.kafka.support.SendResult;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardGrade;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardType;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.HandCardInterceptedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.InfluenceTracedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.InterceptedHandCard;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.ForesightRevealedEvent;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.ForesightRevealedOutcome;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.ForesightRevealedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ProbabilityStateRevealedOutcomeState;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ProbabilityStateRevealedPayload;
import io.github.temporalrift.read.shared.PlayerPrincipal;
import io.github.temporalrift.read.shared.infrastructure.config.PlayerAuthenticationToken;

/**
 * End-to-end proof of issue #8: publishes a realistic event sequence on {@code game.events}/{@code
 * timeline.events} and asserts {@code GET /state} reflects it — the spec's "rebuild from events", "phase
 * advances", "own faction private / other factions hidden until reveal", and "non-participant is rejected"
 * scenarios.
 */
@ReadServiceIntegrationTest
class PlayerGameStateIT {

    private static final String GAME_EVENTS_TOPIC = "game.events";
    private static final String TIMELINE_EVENTS_TOPIC = "timeline.events";
    private static final JsonKafkaHeaderMapper HEADER_MAPPER = new JsonKafkaHeaderMapper();

    @Autowired
    KafkaTemplate<Object, Object> kafkaTemplate;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void twoSlotReceiptsRecoverOnlyForTheirActorInEitherTopicOrderAndNeverAfterClose() throws Exception {
        var gameId = UUID.randomUUID();
        var actor = UUID.randomUUID();
        var other = UUID.randomUUID();
        var observer = UUID.randomUUID();
        var firstPlan = UUID.randomUUID();
        var secondPlan = UUID.randomUUID();
        var target = UUID.randomUUID();
        var cardInstance = UUID.randomUUID();
        var otherCardInstance = UUID.randomUUID();
        var card = Map.of(
                "cardInstanceId",
                cardInstance,
                "cardType",
                "PUSH",
                "grade",
                "I",
                "targetEventId",
                target,
                "targetOutcomeId",
                UUID.randomUUID());
        var receipt = Map.of(
                "gameId",
                gameId,
                "eraNumber",
                1,
                "roundNumber",
                1,
                "plan",
                Map.of("playerId", actor, "planId", firstPlan, "card", card));
        var actorReceiptId = UUID.randomUUID();
        publish("game.actor-round-plans", "ActorRoundPlanLocked", gameId, receipt, actorReceiptId);
        awaitProcessed(actorReceiptId, "projection.actor-round-plans");

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(actor, other, observer),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        publish(
                GAME_EVENTS_TOPIC,
                "RoundActionModeSelected",
                gameId,
                Map.of("gameId", gameId, "actionMode", "TWO_SLOT"));
        publish(GAME_EVENTS_TOPIC, "EraStarted", gameId, eraStarted(gameId, 1, actor, other, observer));
        for (var entry : Map.of(actor, cardInstance, other, otherCardInstance).entrySet()) {
            publish(
                    GAME_EVENTS_TOPIC,
                    "HandSelected",
                    gameId,
                    Map.of(
                            "gameId",
                            gameId,
                            "eraNumber",
                            1,
                            "playerId",
                            entry.getKey(),
                            "selectionOrigin",
                            "PLAYER",
                            "cards",
                            List.of(Map.of("cardInstanceId", entry.getValue(), "cardType", "PUSH", "grade", "I"))));
        }
        publish(
                GAME_EVENTS_TOPIC,
                "ActionRoundStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        1,
                        "timerSeconds",
                        60,
                        "pendingPlayerIds",
                        List.of(actor, other, observer)));
        awaitPhase(gameId, "ACTION_ROUND_1");
        publishBoard(gameId, 1);
        assertActorReceipt(gameId, actor, firstPlan, target);
        assertThat(stateBody(gameId, observer)).doesNotContain(target.toString(), firstPlan.toString());
        publishFutureRoundFacts(gameId, other);
        assertActorReceipt(gameId, actor, firstPlan, target);

        for (var player : List.of(actor, other)) {
            var eventId = UUID.randomUUID();
            publish(
                    GAME_EVENTS_TOPIC,
                    "RoundParticipantReady",
                    gameId,
                    Map.of("gameId", gameId, "eraNumber", 1, "roundNumber", 1, "playerId", player),
                    eventId);
            awaitProcessed(eventId, "projection.game-events");
        }
        var specialTarget = UUID.randomUUID();
        var otherCard = new HashMap<>(card);
        otherCard.put("cardInstanceId", otherCardInstance);
        var otherReceipt = Map.of(
                "gameId",
                gameId,
                "eraNumber",
                1,
                "roundNumber",
                1,
                "plan",
                Map.of(
                        "playerId",
                        other,
                        "planId",
                        secondPlan,
                        "card",
                        otherCard,
                        "special",
                        Map.of("specialAction", "REWEAVE", "targetEventId", specialTarget)));
        assertThat(objectMapper
                        .readTree(stateBody(gameId, other))
                        .path("myRoundPlan")
                        .path("cardAvailable")
                        .asBoolean())
                .isFalse();
        var otherReceiptId = UUID.randomUUID();
        publish("game.actor-round-plans", "ActorRoundPlanLocked", gameId, otherReceipt, otherReceiptId);
        awaitProcessed(otherReceiptId, "projection.actor-round-plans");
        assertThat(stateBody(gameId, other)).contains(secondPlan.toString(), specialTarget.toString());
        assertThat(objectMapper
                        .readTree(stateBody(gameId, other))
                        .path("myHand")
                        .isEmpty())
                .isTrue();
        assertObserverReadiness(gameId, observer, actor, other, List.of(target, specialTarget, firstPlan, secondPlan));

        var closeId = UUID.randomUUID();
        publish(
                GAME_EVENTS_TOPIC,
                "ActionRoundClosed",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        1,
                        "closedReason",
                        "ALL_SUBMITTED",
                        "totalActions",
                        2),
                closeId);
        awaitProcessed(closeId, "projection.game-events");
        var lateId = UUID.randomUUID();
        publish("game.actor-round-plans", "ActorRoundPlanLocked", gameId, receipt, lateId);
        awaitProcessed(lateId, "projection.actor-round-plans");
        assertThat(stateBody(gameId, actor)).doesNotContain(firstPlan.toString(), target.toString());
        publish(
                GAME_EVENTS_TOPIC,
                "ActionRoundStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        2,
                        "timerSeconds",
                        60,
                        "pendingPlayerIds",
                        List.of(actor, other, observer)));
        awaitPhase(gameId, "ACTION_ROUND_2");
        var staleReadyId = UUID.randomUUID();
        publish(
                GAME_EVENTS_TOPIC,
                "RoundParticipantReady",
                gameId,
                Map.of("gameId", gameId, "eraNumber", 1, "roundNumber", 1, "playerId", actor),
                staleReadyId);
        awaitProcessed(staleReadyId, "projection.game-events");
        assertNextRoundIsClean(gameId, actor, firstPlan, target);
    }

    private void assertNextRoundIsClean(UUID gameId, UUID actor, UUID firstPlan, UUID target) throws Exception {
        var nextView = stateBody(gameId, actor);
        assertThat(nextView).doesNotContain(firstPlan.toString(), target.toString());
        assertThat(objectMapper.readTree(nextView).path("readyPlayerIds").isEmpty())
                .isTrue();
    }

    private void publishFutureRoundFacts(UUID gameId, UUID playerId) {
        var readyId = UUID.randomUUID();
        publish(
                GAME_EVENTS_TOPIC,
                "RoundParticipantReady",
                gameId,
                Map.of("gameId", gameId, "eraNumber", 2, "roundNumber", 1, "playerId", playerId),
                readyId);
        awaitProcessed(readyId, "projection.game-events");
        var closeId = UUID.randomUUID();
        publish(
                GAME_EVENTS_TOPIC,
                "ActionRoundClosed",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        2,
                        "roundNumber",
                        1,
                        "closedReason",
                        "ALL_SUBMITTED",
                        "totalActions",
                        2),
                closeId);
        awaitProcessed(closeId, "projection.game-events");
    }

    private void assertActorReceipt(UUID gameId, UUID actor, UUID firstPlan, UUID target) throws Exception {
        var actorView = objectMapper.readTree(stateBody(gameId, actor));
        assertThat(actorView.path("myHand").isEmpty()).isTrue();
        assertThat(actorView.path("actionMode").asString()).isEqualTo("TWO_SLOT");
        assertThat(actorView.path("myRoundPlan").path("planId").asString()).isEqualTo(firstPlan.toString());
        assertThat(actorView
                        .path("myRoundPlan")
                        .path("card")
                        .path("targetEventId")
                        .asString())
                .isEqualTo(target.toString());
        assertThat(actorView.path("deadlines").path("actionRoundExpiresAt").isString())
                .isTrue();
    }

    private void assertObserverReadiness(UUID gameId, UUID observer, UUID actor, UUID other, List<UUID> privateIds)
            throws Exception {
        var observerView = stateBody(gameId, observer);
        assertThat(objectMapper.readTree(observerView).path("readyPlayerIds"))
                .containsExactlyInAnyOrder(objectMapper.valueToTree(actor), objectMapper.valueToTree(other));
        assertThat(observerView)
                .doesNotContain(privateIds.stream().map(UUID::toString).toArray(String[]::new));
    }

    @Test
    void roundSummaryPublished_replacesTheSharedLastRoundSummaryWithoutExposingPrivateActionDetails() throws Exception {
        var gameId = UUID.randomUUID();
        var player1 = UUID.randomUUID();
        var player2 = UUID.randomUUID();
        var player3 = UUID.randomUUID();
        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(player1, player2),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, player1);
        awaitPlayerGameStateRowExists(gameId, player2);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastRoundSummary").value(nullValue()));

        publish(
                GAME_EVENTS_TOPIC,
                "RoundSummaryPublished",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        1,
                        "actionSummaries",
                        List.of(Map.of(
                                "playerId",
                                player1,
                                "actionCategory",
                                "PROBABILITY_SHIFTER",
                                "actionFamily",
                                "CARD",
                                "skipped",
                                false))));
        awaitLastRoundSummary(gameId, 1);
        publish(
                GAME_EVENTS_TOPIC,
                "RoundSummaryPublished",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        2,
                        "actionSummaries",
                        List.of(
                                Map.of(
                                        "playerId",
                                        player2,
                                        "actionCategory",
                                        "INFORMATION",
                                        "actionFamily",
                                        "CARD",
                                        "skipped",
                                        true),
                                Map.of(
                                        "playerId",
                                        player1,
                                        "actionCategory",
                                        "PROBABILITY_SHIFTER",
                                        "actionFamily",
                                        "CARD",
                                        "skipped",
                                        false),
                                // A player who played no card at all: actionCategory/actionFamily are
                                // legitimately absent (not just false-skipped-with-a-category), per the
                                // event contract's ActionSummary schema, which only requires playerId/skipped.
                                Map.of("playerId", player3, "skipped", true))));
        awaitLastRoundSummary(gameId, 2);
        publishBoard(gameId, 1);

        publish(
                GAME_EVENTS_TOPIC,
                "ActionRoundStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        3,
                        "timerSeconds",
                        30,
                        "pendingPlayerIds",
                        List.of(player1, player2)));
        awaitLastRoundSummary(gameId, 2);

        for (var playerId : List.of(player1, player2)) {
            mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                            .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(playerId)))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.lastRoundSummary.roundNumber").value(2))
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[0].playerId")
                            .value(player2.toString()))
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[0].actionCategory")
                            .value("INFORMATION"))
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[0].actionFamily")
                            .value("CARD"))
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[0].skipped")
                            .value(true))
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[0].cardType")
                            .doesNotExist())
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[0].targetEventId")
                            .doesNotExist())
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[1].playerId")
                            .value(player1.toString()))
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[1].actionCategory")
                            .value("PROBABILITY_SHIFTER"))
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[2].playerId")
                            .value(player3.toString()))
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[2].skipped")
                            .value(true))
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[2].actionCategory")
                            .doesNotExist())
                    .andExpect(jsonPath("$.lastRoundSummary.actionSummaries[2].actionFamily")
                            .doesNotExist());
        }

        assertThat(jdbcTemplate.queryForObject(
                        "SELECT action_category FROM game_projection_last_round_summary_action "
                                + "WHERE game_id = ? AND player_id = ?",
                        String.class,
                        gameId,
                        player3))
                .isNull();
    }

    @Test
    void fullEventSequence_reflectsInGetState_andHidesFactionUntilRevealed() throws Exception {
        var gameId = UUID.randomUUID();
        var player1 = UUID.randomUUID();
        var player2 = UUID.randomUUID();
        var eventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        var cardInstanceId = UUID.randomUUID();
        var selectedCardInstanceIds =
                List.of(cardInstanceId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        var pendingCardInstanceId = UUID.randomUUID();
        var expiresAt = "2026-08-15T00:00:00Z";

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(player1, player2),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, player1);

        publish(
                GAME_EVENTS_TOPIC,
                "FactionAssigned",
                gameId,
                Map.of("gameId", gameId, "playerId", player1, "faction", "ERASERS"));
        awaitMyFaction(gameId, player1, "ERASERS");

        // Before FactionRevealed: player2's own view shows their faction unset; player1's is never visible to
        // player2 in the shared `players[]` list.
        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player2)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.players[?(@.playerId == '%s')].playerName", player1)
                        .value(contains("Player 1")))
                .andExpect(jsonPath("$.players[?(@.playerId == '%s')].playerName", player2)
                        .value(contains("Player 2")))
                // faction is omitted (default-property-inclusion: non_null), not present-with-null, when unset.
                .andExpect(jsonPath("$.players[?(@.playerId=='" + player1 + "')].faction")
                        .isEmpty());

        publish(
                GAME_EVENTS_TOPIC,
                "EraStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "carryOverEventIds",
                        List.of(),
                        "playerIds",
                        List.of(player1, player2)));

        publish(
                GAME_EVENTS_TOPIC,
                "EventsDrawn",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "events",
                        List.of(Map.of(
                                "eventId",
                                eventId,
                                "theme",
                                "CONFLICT",
                                "successorThemes",
                                List.of("POLITICS", "SURVIVAL"),
                                "title",
                                "Test Event",
                                "carryOverState",
                                "FRESH",
                                "outcomes",
                                List.of(Map.of(
                                        "outcomeId", outcomeId, "description", "d", "initialProbability", 100))))));
        publishOpening(gameId, 1, eventId, outcomeId, 100);

        publish(
                GAME_EVENTS_TOPIC,
                "HandDealt",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "playerId",
                        player1,
                        "requiredSelectionCount",
                        5,
                        "selectionExpiresAt",
                        expiresAt,
                        "cards",
                        List.of(
                                dealtCard(selectedCardInstanceIds.get(0), "PUSH", "II", 1),
                                dealtCard(selectedCardInstanceIds.get(1), "SCAN", "I", 2),
                                dealtCard(selectedCardInstanceIds.get(2), "TRACE", "I", 3),
                                dealtCard(selectedCardInstanceIds.get(3), "SWING", "III", 4),
                                dealtCard(selectedCardInstanceIds.get(4), "JAM", "II", 5),
                                dealtCard(pendingCardInstanceId, "DECOY", "I", 6),
                                dealtCard(UUID.randomUUID(), "SUPPRESS", "II", 7))));
        awaitPendingHandSelectionCardCount(gameId, player1, 7);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("HAND_SELECTION"))
                .andExpect(jsonPath("$.myHand").isEmpty())
                .andExpect(jsonPath("$.pendingHandSelection.cards.length()").value(7))
                .andExpect(jsonPath("$.pendingHandSelection.cards[0].cardInstanceId")
                        .value(cardInstanceId.toString()))
                .andExpect(jsonPath("$.pendingHandSelection.cards[0].grade").value("II"))
                .andExpect(jsonPath("$.pendingHandSelection.cards[0].dealSlot").value(1))
                .andExpect(jsonPath("$.pendingHandSelection.requiredSelectionCount")
                        .value(5))
                .andExpect(jsonPath("$.pendingHandSelection.expiresAt").value(expiresAt));

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player2)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingHandSelection").doesNotExist());

        publish(
                GAME_EVENTS_TOPIC,
                "HandSelected",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "playerId",
                        player1,
                        "selectionOrigin",
                        "PLAYER",
                        "cards",
                        List.of(
                                dealtCard(selectedCardInstanceIds.get(0), "PUSH", "II", 1),
                                dealtCard(selectedCardInstanceIds.get(1), "SCAN", "I", 2),
                                dealtCard(selectedCardInstanceIds.get(2), "TRACE", "I", 3),
                                dealtCard(selectedCardInstanceIds.get(3), "SWING", "III", 4),
                                dealtCard(selectedCardInstanceIds.get(4), "JAM", "II", 5))));
        awaitMyHandSize(gameId, player1, 5);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("ERA_START"))
                .andExpect(jsonPath("$.pendingHandSelection").doesNotExist())
                .andExpect(jsonPath("$.myHand.length()").value(5))
                .andExpect(jsonPath("$.myHand[0].grade").value("II"));

        publish(
                GAME_EVENTS_TOPIC,
                "ActionRoundStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        1,
                        "timerSeconds",
                        60,
                        "pendingPlayerIds",
                        List.of(player1, player2)));
        awaitPhase(gameId, "ACTION_ROUND_1");

        var readyId = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "RoundParticipantReady",
                        gameId,
                        Map.of("gameId", gameId, "eraNumber", 1, "roundNumber", 1, "playerId", player1),
                        readyId)
                .join();
        awaitProcessed(readyId, "projection.game-events");
        awaitMyHandSize(gameId, player1, 5);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..targetEventIds").doesNotExist());

        publish(GAME_EVENTS_TOPIC, "ResolutionStarted", gameId, Map.of("gameId", gameId, "eraNumber", 1));
        awaitPhase(gameId, "RESOLUTION");

        publish(
                TIMELINE_EVENTS_TOPIC,
                "OutcomeApplied",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "eventId",
                        eventId,
                        "winningOutcomeId",
                        outcomeId,
                        "consequentialErasures",
                        List.of(),
                        "finalProbabilities",
                        List.of()));
        awaitActiveEventRemoved(gameId, eventId);

        var bankId = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "ObjectiveMarksBanked",
                        gameId,
                        Map.of(
                                "gameId",
                                gameId,
                                "eraNumber",
                                1,
                                "marks",
                                List.of(
                                        Map.of("playerId", player1, "delta", 1, "total", 1),
                                        Map.of("playerId", player2, "delta", 0, "total", 0))),
                        bankId)
                .join();
        awaitProcessed(bankId, "projection.game-events");

        publish(
                GAME_EVENTS_TOPIC,
                "EraEnded",
                gameId,
                Map.of("gameId", gameId, "eraNumber", 1, "cascadedParadoxCount", 0, "nextEraNumber", 2));
        awaitPhase(gameId, "ERA_END");

        publish(
                GAME_EVENTS_TOPIC,
                "FactionRevealed",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "reveals",
                        List.of(
                                Map.of("playerId", player1, "faction", "ERASERS"),
                                Map.of("playerId", player2, "faction", "WEAVERS"))));

        publish(
                GAME_EVENTS_TOPIC,
                "GameEnded",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "endReason",
                        "TIMELINE_STABILIZED",
                        "finalScores",
                        List.of(
                                Map.of("playerId", player1, "faction", "ERASERS", "objectiveMarks", 1),
                                Map.of("playerId", player2, "faction", "WEAVERS", "objectiveMarks", 0))));
        awaitPhase(gameId, "GAME_ENDED");

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eraNumber").value(1))
                .andExpect(jsonPath("$.phase").value("GAME_ENDED"))
                .andExpect(jsonPath("$.myFaction").value("ERASERS"))
                .andExpect(jsonPath("$.myObjectiveMarks").value(1))
                .andExpect(jsonPath("$.myScore").doesNotExist())
                .andExpect(jsonPath("$.activeEvents").isEmpty())
                .andExpect(jsonPath("$.players[?(@.playerId=='" + player2 + "')].faction")
                        .value(contains("WEAVERS")));
    }

    @Test
    void paradoxResolutionPhase_opensThenClosesBackToResolution() throws Exception {
        var gameId = UUID.randomUUID();
        var player1 = UUID.randomUUID();
        var paradox1 = UUID.randomUUID();
        var paradox2 = UUID.randomUUID();

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(player1),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, player1);

        publish(GAME_EVENTS_TOPIC, "ResolutionStarted", gameId, Map.of("gameId", gameId, "eraNumber", 1));
        awaitPhase(gameId, "RESOLUTION");
        publishBoard(gameId, 1);

        var affectedEventId = UUID.randomUUID();
        var affectedOutcomeId = UUID.randomUUID();
        publish(
                TIMELINE_EVENTS_TOPIC,
                "ParadoxDetected",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "paradoxes",
                        List.of(
                                detectedParadox(paradox1, "DEAD_HEAT", affectedEventId, affectedOutcomeId),
                                detectedParadox(paradox2, "CHAIN_CONFLICT", affectedEventId, affectedOutcomeId))));
        publish(
                TIMELINE_EVENTS_TOPIC,
                "ParadoxResolutionPhaseStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "paradoxIds",
                        List.of(paradox1, paradox2),
                        "timerSeconds",
                        60));
        awaitPhase(gameId, "PARADOX_RESOLUTION");

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("PARADOX_RESOLUTION"))
                .andExpect(jsonPath("$.phaseContext.paradoxIds").doesNotExist())
                .andExpect(jsonPath("$.phaseContext.paradoxes[0].paradoxId").value(paradox1.toString()))
                .andExpect(jsonPath("$.phaseContext.paradoxes[0].type").value("DEAD_HEAT"))
                .andExpect(
                        jsonPath("$.phaseContext.paradoxes[0].affectedEventId").value(affectedEventId.toString()))
                .andExpect(jsonPath("$.phaseContext.paradoxes[0].affectedOutcomeIds[0]")
                        .value(affectedOutcomeId.toString()))
                .andExpect(jsonPath("$.phaseContext.paradoxes[1].type").value("CHAIN_CONFLICT"));

        publish(
                TIMELINE_EVENTS_TOPIC,
                "ParadoxResolved",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "paradoxId",
                        paradox1,
                        "resolvedByPlayerIds",
                        List.of(player1)));
        awaitPendingParadoxCount(gameId, 1);

        // One of two paradoxes still pending — phase must stay open.
        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phaseContext.paradoxes.length()").value(1))
                .andExpect(jsonPath("$.phaseContext.paradoxes[0].paradoxId").value(paradox2.toString()))
                .andExpect(jsonPath("$.phase").value("PARADOX_RESOLUTION"));

        publish(
                TIMELINE_EVENTS_TOPIC,
                "ParadoxCascaded",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "paradoxIds",
                        List.of(paradox2),
                        "affectedEventId",
                        UUID.randomUUID(),
                        "carryForwardProbabilityState",
                        List.of()));
        awaitPhase(gameId, "RESOLUTION");
    }

    @Test
    void playersPendingPlayersAndParadoxes_followSeatAndPhaseStartOrder() throws Exception {
        var gameId = UUID.randomUUID();
        var random = new Random();
        // Ids that sort against the roster and phase order in every uuid order, so only the stored order can pass.
        var cy = new UUID(-1L, random.nextLong());
        var ada = new UUID(1L, random.nextLong());
        var ben = new UUID(2L, random.nextLong());
        var p2 = new UUID(-1L, random.nextLong());
        var p1 = new UUID(1L, random.nextLong());
        var p3 = new UUID(2L, random.nextLong());

        // Ben's row exists before the roster, so it is stored first.
        var disconnected = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "PlayerDisconnected",
                        gameId,
                        Map.of("gameId", gameId, "playerId", ben),
                        disconnected)
                .join();
        awaitProcessed(disconnected, "projection.game-events");
        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(cy, ada, ben),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, ben);
        publish(
                GAME_EVENTS_TOPIC,
                "EraStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "carryOverEventIds",
                        List.of(),
                        "playerIds",
                        List.of(cy, ada, ben)));
        awaitEraAndPhase(gameId, 1, "ERA_START");
        publishBoard(gameId, 1);

        var roundStarted = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "ActionRoundStarted",
                        gameId,
                        Map.of(
                                "gameId",
                                gameId,
                                "eraNumber",
                                1,
                                "roundNumber",
                                1,
                                "timerSeconds",
                                60,
                                "pendingPlayerIds",
                                List.of(cy, ada, ben)),
                        roundStarted)
                .join();
        awaitProcessed(roundStarted, "projection.game-events");
        var passed = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "RoundParticipantReady",
                        gameId,
                        Map.of("gameId", gameId, "eraNumber", 1, "roundNumber", 1, "playerId", ada),
                        passed)
                .join();
        awaitProcessed(passed, "projection.game-events");

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(ada)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.players[*].playerId")
                        .value(contains(cy.toString(), ada.toString(), ben.toString())))
                .andExpect(jsonPath("$.players[2].isConnected").value(false))
                .andExpect(jsonPath("$.readyPlayerIds").value(contains(ada.toString())));

        publish(GAME_EVENTS_TOPIC, "ResolutionStarted", gameId, Map.of("gameId", gameId, "eraNumber", 1));
        awaitPhase(gameId, "RESOLUTION");
        var affectedEventId = UUID.randomUUID();
        var affectedOutcomeId = UUID.randomUUID();
        publish(
                TIMELINE_EVENTS_TOPIC,
                "ParadoxDetected",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "paradoxes",
                        List.of(
                                detectedParadox(p1, "DEAD_HEAT", affectedEventId, affectedOutcomeId),
                                detectedParadox(p2, "CHAIN_CONFLICT", affectedEventId, affectedOutcomeId),
                                detectedParadox(p3, "DEAD_HEAT", affectedEventId, affectedOutcomeId))));
        publish(
                TIMELINE_EVENTS_TOPIC,
                "ParadoxResolutionPhaseStarted",
                gameId,
                Map.of("gameId", gameId, "eraNumber", 1, "paradoxIds", List.of(p2, p1, p3), "timerSeconds", 60));
        awaitPhase(gameId, "PARADOX_RESOLUTION");

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(ada)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phaseContext.paradoxes[*].paradoxId")
                        .value(contains(p2.toString(), p1.toString(), p3.toString())));

        publish(
                TIMELINE_EVENTS_TOPIC,
                "ParadoxResolved",
                gameId,
                Map.of("gameId", gameId, "eraNumber", 1, "paradoxId", p1, "resolvedByPlayerIds", List.of(ada)));
        awaitPendingParadoxCount(gameId, 2);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(ada)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phaseContext.paradoxes[*].paradoxId")
                        .value(contains(p2.toString(), p3.toString())));
    }

    @Test
    void paradoxPhase_arrivingBeforeGameStarted_isAppliedWithoutRetryAndSurvivesGameStarted() throws Exception {
        var gameId = UUID.randomUUID();
        var playerId = UUID.randomUUID();
        var paradoxId = UUID.randomUUID();
        var paradoxEventId = UUID.randomUUID();

        publish(
                        TIMELINE_EVENTS_TOPIC,
                        "ParadoxResolutionPhaseStarted",
                        gameId,
                        Map.of("gameId", gameId, "eraNumber", 1, "paradoxIds", List.of(paradoxId), "timerSeconds", 60),
                        paradoxEventId)
                .join();
        awaitProcessed(paradoxEventId, "projection.timeline-events");
        awaitEraAndPhase(gameId, 1, "PARADOX_RESOLUTION");
        awaitPendingParadoxCount(gameId, 1);

        var gameStartedEventId = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "GameStarted",
                        gameId,
                        Map.of(
                                "gameId",
                                gameId,
                                "objectiveMarkRules",
                                Map.of("maxEras", 5, "maxMarksPerEra", 1),
                                "lobbyId",
                                UUID.randomUUID(),
                                "players",
                                roster(playerId),
                                "totalFactions",
                                3,
                                "deckSize",
                                30),
                        gameStartedEventId)
                .join();
        awaitProcessed(gameStartedEventId, "projection.game-events");
        awaitPlayerGameStateRowExists(gameId, playerId);
        awaitEraAndPhase(gameId, 1, "PARADOX_RESOLUTION");
        publishBoard(gameId, 1);
        awaitPendingParadoxCount(gameId, 1);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(playerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eraNumber").value(1))
                .andExpect(jsonPath("$.phase").value("PARADOX_RESOLUTION"));
    }

    @Test
    void carriedEventsDrawn_forFutureEraAdvanceProjectionExposingOnlyPrintedWeights() throws Exception {
        var gameId = UUID.randomUUID();
        var playerId = UUID.randomUUID();
        var otherPlayerId = UUID.randomUUID();
        var activeEventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(playerId, otherPlayerId),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, playerId);
        publish(
                GAME_EVENTS_TOPIC,
                "EraStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "carryOverEventIds",
                        List.of(),
                        "playerIds",
                        List.of(playerId, otherPlayerId)));
        awaitEraAndPhase(gameId, 1, "ERA_START");
        publish(
                GAME_EVENTS_TOPIC,
                "EraEnded",
                gameId,
                Map.of("gameId", gameId, "eraNumber", 1, "cascadedParadoxCount", 0, "nextEraNumber", 2));
        awaitEraAndPhase(gameId, 1, "ERA_END");

        var eventsDrawnEventId = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "EventsDrawn",
                        gameId,
                        Map.of(
                                "gameId",
                                gameId,
                                "eraNumber",
                                2,
                                "events",
                                List.of(Map.of(
                                        "eventId",
                                        activeEventId,
                                        "theme",
                                        "CONFLICT",
                                        "successorThemes",
                                        List.of("POLITICS", "SURVIVAL"),
                                        "title",
                                        "Early next-era event",
                                        "carryOverState",
                                        "CASCADED",
                                        "outcomes",
                                        List.of(Map.of(
                                                "outcomeId",
                                                outcomeId,
                                                "description",
                                                "outcome",
                                                "initialProbability",
                                                50))))),
                        eventsDrawnEventId)
                .join();
        awaitProcessed(eventsDrawnEventId, "projection.game-events");
        awaitEraAndPhase(gameId, 2, "ERA_START");
        awaitActiveEventExists(gameId, activeEventId);
        publishOpening(gameId, 2, activeEventId, outcomeId, 50);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(playerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eraNumber").value(2))
                .andExpect(jsonPath("$.phase").value("ERA_START"))
                .andExpect(jsonPath("$.activeEvents[0].eventId").value(activeEventId.toString()))
                .andExpect(jsonPath("$.activeEvents[0].carryOverState").value("CASCADED"))
                .andExpect(jsonPath("$.activeEvents[0].outcomes[0].initialProbability")
                        .value(50));

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(otherPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeEvents[0].eventId").value(activeEventId.toString()))
                .andExpect(jsonPath("$.activeEvents[0].outcomes[0].initialProbability")
                        .value(50));

        var delayedEraStartedEventId = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "EraStarted",
                        gameId,
                        Map.of(
                                "gameId",
                                gameId,
                                "eraNumber",
                                2,
                                "carryOverEventIds",
                                List.of(),
                                "playerIds",
                                List.of(playerId, otherPlayerId)),
                        delayedEraStartedEventId)
                .join();
        awaitProcessed(delayedEraStartedEventId, "projection.game-events");
        awaitEraAndPhase(gameId, 2, "ERA_START");
        awaitActiveEventExists(gameId, activeEventId);
    }

    @Test
    void activeEvents_followTheDrawsRevealOrderThroughRedeliveryAndResolution() throws Exception {
        var gameId = UUID.randomUUID();
        var playerId = UUID.randomUUID();
        var otherPlayerId = UUID.randomUUID();
        var carried = UUID.randomUUID();
        var first = UUID.randomUUID();
        var third = UUID.randomUUID();

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(playerId, otherPlayerId),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, playerId);
        publish(
                GAME_EVENTS_TOPIC,
                "EraStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "carryOverEventIds",
                        List.of(),
                        "playerIds",
                        List.of(playerId, otherPlayerId)));
        awaitEraAndPhase(gameId, 1, "ERA_START");
        // Era 1 draws the event that later carries over; its EraEnded never arrives before era 2 is drawn, so the
        // era-1 row is still stored, ahead of every era-2 row, when era 2 lists it in the middle.
        var eraOneDraw = UUID.randomUUID();
        publish(GAME_EVENTS_TOPIC, "EventsDrawn", gameId, eventsDrawn(gameId, 1, drawn(carried, "FRESH")), eraOneDraw)
                .join();
        awaitProcessed(eraOneDraw, "projection.game-events");

        var eraTwo = eventsDrawn(gameId, 2, drawn(first, "FRESH"), drawn(carried, "CASCADED"), drawn(third, "FRESH"));
        var eraTwoDraw = UUID.randomUUID();
        publish(GAME_EVENTS_TOPIC, "EventsDrawn", gameId, eraTwo, eraTwoDraw).join();
        awaitProcessed(eraTwoDraw, "projection.game-events");
        publishOpening(gameId, eraTwo);
        assertActiveEvents(gameId, playerId, List.of(first, carried, third), List.of("FRESH", "CASCADED", "FRESH"));

        var redelivery = UUID.randomUUID();
        publish(GAME_EVENTS_TOPIC, "EventsDrawn", gameId, eraTwo, redelivery).join();
        awaitProcessed(redelivery, "projection.game-events");
        assertActiveEvents(gameId, playerId, List.of(first, carried, third), List.of("FRESH", "CASCADED", "FRESH"));

        publish(
                TIMELINE_EVENTS_TOPIC,
                "OutcomeApplied",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        2,
                        "eventId",
                        carried,
                        "winningOutcomeId",
                        UUID.randomUUID(),
                        "consequentialErasures",
                        List.of(),
                        "finalProbabilities",
                        List.of()));
        awaitActiveEventRemoved(gameId, carried);
        assertActiveEvents(gameId, playerId, List.of(first, third), List.of("FRESH", "FRESH"));
    }

    private void assertActiveEvents(UUID gameId, UUID playerId, List<UUID> eventIds, List<String> carryOverStates)
            throws Exception {
        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(playerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeEvents[*].eventId")
                        .value(contains(eventIds.stream().map(UUID::toString).toArray())))
                .andExpect(jsonPath("$.activeEvents[*].carryOverState").value(contains(carryOverStates.toArray())));
    }

    private static Map<String, Object> eventsDrawn(UUID gameId, int eraNumber, Map<?, ?>... events) {
        return Map.of("gameId", gameId, "eraNumber", eraNumber, "events", List.of(events));
    }

    private static Map<String, Object> drawn(UUID eventId, String carryOverState) {
        return Map.of(
                "eventId",
                eventId,
                "theme",
                "CONFLICT",
                "successorThemes",
                List.of("POLITICS", "SURVIVAL"),
                "title",
                "Event",
                "carryOverState",
                carryOverState,
                "outcomes",
                List.of(Map.of("outcomeId", UUID.randomUUID(), "description", "outcome", "initialProbability", 50)));
    }

    private Map<String, Object> availabilityFact(UUID gameId, int eraNumber, int roundNumber, UUID playerId) {
        return Map.of(
                "gameId",
                gameId,
                "eraNumber",
                eraNumber,
                "roundNumber",
                roundNumber,
                "playerId",
                playerId,
                "specials",
                List.of(
                        Map.of(
                                "specialAction",
                                "ANNIHILATE",
                                "available",
                                false,
                                "unavailableReason",
                                "NOT_ELIGIBLE_THIS_ROUND"),
                        Map.of("specialAction", "CORRUPT", "available", true),
                        Map.of("specialAction", "CASCADE", "available", true)));
    }

    private String stateBody(UUID gameId, UUID viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(viewer)))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    void specialAvailability_isServedToTheCallerOnlyForTheCurrentRoundAndSurvivesRedelivery() throws Exception {
        var gameId = UUID.randomUUID();
        var player = UUID.randomUUID();
        var other = UUID.randomUUID();
        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(player, other),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, player);
        publish(
                GAME_EVENTS_TOPIC,
                "EraStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "carryOverEventIds",
                        List.of(),
                        "playerIds",
                        List.of(player, other)));
        publish(
                GAME_EVENTS_TOPIC,
                "ActionRoundStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        1,
                        "timerSeconds",
                        60,
                        "pendingPlayerIds",
                        List.of(player, other)));
        awaitPhase(gameId, "ACTION_ROUND_1");
        publishBoard(gameId, 1);
        assertThat(stateBody(gameId, player)).doesNotContain("mySpecialAvailability");

        var round1Fact = UUID.randomUUID();
        publish(
                GAME_EVENTS_TOPIC,
                "SpecialActionAvailabilityReported",
                gameId,
                availabilityFact(gameId, 1, 1, player),
                round1Fact);
        awaitProcessed(round1Fact, "projection.game-events");

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mySpecialAvailability.length()").value(3))
                .andExpect(jsonPath("$.mySpecialAvailability[0].specialAction").value("ANNIHILATE"))
                .andExpect(jsonPath("$.mySpecialAvailability[0].isAvailableThisRound")
                        .value(false))
                .andExpect(
                        jsonPath("$.mySpecialAvailability[0].unavailableReason").value("NOT_ELIGIBLE_THIS_ROUND"))
                .andExpect(jsonPath("$.mySpecialAvailability[1].specialAction").value("CORRUPT"))
                .andExpect(jsonPath("$.mySpecialAvailability[2].specialAction").value("CASCADE"));
        assertThat(stateBody(gameId, player)).contains("\"unavailableReason\":null");
        assertThat(stateBody(gameId, other))
                .doesNotContain("mySpecialAvailability")
                .doesNotContain("ANNIHILATE");

        // A redelivery of the same event id changes nothing, even when its content differs.
        var sentinel = UUID.randomUUID();
        publish(
                GAME_EVENTS_TOPIC,
                "SpecialActionAvailabilityReported",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        1,
                        "playerId",
                        player,
                        "specials",
                        List.of(
                                Map.of("specialAction", "ANNIHILATE", "available", true),
                                Map.of("specialAction", "CORRUPT", "available", true),
                                Map.of("specialAction", "CASCADE", "available", true))),
                round1Fact);
        publish(
                GAME_EVENTS_TOPIC,
                "SpecialActionAvailabilityReported",
                gameId,
                availabilityFact(gameId, 1, 1, other),
                sentinel);
        awaitProcessed(sentinel, "projection.game-events");
        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player)))))
                .andExpect(jsonPath("$.mySpecialAvailability[0].isAvailableThisRound")
                        .value(false));

        // Round 2 opens: the round 1 fact no longer matches, so the field is absent until its own fact lands.
        publish(
                GAME_EVENTS_TOPIC,
                "ActionRoundStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        2,
                        "timerSeconds",
                        60,
                        "pendingPlayerIds",
                        List.of(player, other)));
        awaitPhase(gameId, "ACTION_ROUND_2");
        assertThat(stateBody(gameId, player)).doesNotContain("mySpecialAvailability");

        var round2Fact = UUID.randomUUID();
        publish(
                GAME_EVENTS_TOPIC,
                "SpecialActionAvailabilityReported",
                gameId,
                availabilityFact(gameId, 1, 2, player),
                round2Fact);
        awaitProcessed(round2Fact, "projection.game-events");
        assertThat(stateBody(gameId, player)).contains("mySpecialAvailability");

        // A late round 1 fact does not replace the round 2 fact.
        var lateRound1 = UUID.randomUUID();
        publish(
                GAME_EVENTS_TOPIC,
                "SpecialActionAvailabilityReported",
                gameId,
                availabilityFact(gameId, 1, 1, player),
                lateRound1);
        awaitProcessed(lateRound1, "projection.game-events");
        assertThat(stateBody(gameId, player)).contains("mySpecialAvailability");
    }

    @Test
    void playerJammed_isVisibleOnlyToTheSuppressedPlayerAndClearsAfterTheNamedRoundOrEra() throws Exception {
        var gameId = UUID.randomUUID();
        var suppressedPlayer = UUID.randomUUID();
        var otherPlayer = UUID.randomUUID();

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(suppressedPlayer, otherPlayer),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, suppressedPlayer);

        publish(
                GAME_EVENTS_TOPIC,
                "EraStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "carryOverEventIds",
                        List.of(),
                        "playerIds",
                        List.of(suppressedPlayer, otherPlayer)));
        publish(
                GAME_EVENTS_TOPIC,
                "ActionRoundStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        1,
                        "timerSeconds",
                        60,
                        "pendingPlayerIds",
                        List.of(suppressedPlayer, otherPlayer)));
        awaitPhase(gameId, "ACTION_ROUND_1");
        publishBoard(gameId, 1);

        publish(
                GAME_EVENTS_TOPIC,
                "PlayerJammed",
                gameId,
                Map.of("gameId", gameId, "eraNumber", 1, "playerId", suppressedPlayer, "jammedUntilRound", 2));
        awaitJammedUntilRound(gameId, suppressedPlayer, 2);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(suppressedPlayer)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myJammedUntilRound").value(2));
        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(otherPlayer)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myJammedUntilRound").value(nullValue()));

        publish(
                GAME_EVENTS_TOPIC,
                "ActionRoundStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "roundNumber",
                        3,
                        "timerSeconds",
                        30,
                        "pendingPlayerIds",
                        List.of(suppressedPlayer, otherPlayer)));
        awaitPhase(gameId, "ACTION_ROUND_3");

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(suppressedPlayer)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myJammedUntilRound").value(nullValue()));
    }

    @Test
    void chainProgress_visibleToEveryPlayerWithoutIdentityAndClearsAtGameEnd() throws Exception {
        var gameId = UUID.randomUUID();
        var player1 = UUID.randomUUID();
        var player2 = UUID.randomUUID();
        var chainId = UUID.randomUUID();
        var weaverPlayerId = UUID.randomUUID();

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(player1, player2),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, player1);
        awaitPlayerGameStateRowExists(gameId, player2);

        publish(
                TIMELINE_EVENTS_TOPIC,
                "ChainLinkAdded",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "chainId",
                        chainId,
                        "playerId",
                        weaverPlayerId,
                        "linkedEventId",
                        UUID.randomUUID(),
                        "linkedOutcomeId",
                        UUID.randomUUID(),
                        "chainLength",
                        1,
                        "eraNumber",
                        1));
        awaitChainState(gameId, "ACTIVE", 1);

        publish(
                TIMELINE_EVENTS_TOPIC,
                "ChainLinkAdded",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "chainId",
                        chainId,
                        "playerId",
                        weaverPlayerId,
                        "linkedEventId",
                        UUID.randomUUID(),
                        "linkedOutcomeId",
                        UUID.randomUUID(),
                        "chainLength",
                        2,
                        "previousLinkEventId",
                        UUID.randomUUID(),
                        "eraNumber",
                        2));
        awaitChainState(gameId, "ACTIVE", 2);

        for (var playerId : List.of(player1, player2)) {
            mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                            .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(playerId)))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.chain.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.chain.length").value(2))
                    .andExpect(jsonPath("$.chain.playerId").doesNotExist())
                    .andExpect(jsonPath("$..brokenByPlayerId").doesNotExist())
                    .andExpect(jsonPath("$..targetPlayerId").doesNotExist());
        }

        publish(
                TIMELINE_EVENTS_TOPIC,
                "ChainBroken",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "chainId",
                        chainId,
                        "playerId",
                        weaverPlayerId,
                        "paradoxId",
                        UUID.randomUUID(),
                        "chainLengthAtBreak",
                        2));
        awaitChainState(gameId, "BROKEN", 2);

        for (var playerId : List.of(player1, player2)) {
            mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                            .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(playerId)))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.chain.status").value("BROKEN"))
                    .andExpect(jsonPath("$.chain.length").value(2))
                    .andExpect(jsonPath("$.chain.playerId").doesNotExist())
                    .andExpect(jsonPath("$.chain.paradoxId").doesNotExist());
        }

        publish(
                GAME_EVENTS_TOPIC,
                "GameEnded",
                gameId,
                Map.of("gameId", gameId, "endReason", "TIMELINE_STABILIZED", "finalScores", List.of()));
        awaitPhase(gameId, "GAME_ENDED");

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chain").value(nullValue()));
    }

    @Test
    void allPlayersAbandoned_retrievedStateRetainsScoresAndRevealsAcrossDuplicateEndings() throws Exception {
        var gameId = UUID.randomUUID();
        var firstPlayer = UUID.randomUUID();
        var secondPlayer = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "GameStarted",
                        gameId,
                        Map.of(
                                "gameId",
                                gameId,
                                "objectiveMarkRules",
                                Map.of("maxEras", 5, "maxMarksPerEra", 1),
                                "lobbyId",
                                UUID.randomUUID(),
                                "players",
                                roster(firstPlayer, secondPlayer),
                                "totalFactions",
                                3,
                                "deckSize",
                                30))
                .join();
        awaitPlayerGameStateRowExists(gameId, firstPlayer);
        awaitPlayerGameStateRowExists(gameId, secondPlayer);

        var ending = Map.of(
                "gameId",
                gameId,
                "endReason",
                "ALL_PLAYERS_ABANDONED",
                "finalScores",
                List.of(
                        Map.of("playerId", firstPlayer, "faction", "PROPHETS", "objectiveMarks", 3),
                        Map.of("playerId", secondPlayer, "faction", "WEAVERS", "objectiveMarks", 2)));
        var endingEventId = UUID.randomUUID();
        publish(GAME_EVENTS_TOPIC, "GameEnded", gameId, ending, endingEventId).join();
        var revealEventId = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "FactionRevealed",
                        gameId,
                        Map.of(
                                "gameId",
                                gameId,
                                "reveals",
                                List.of(
                                        Map.of("playerId", firstPlayer, "faction", "PROPHETS"),
                                        Map.of("playerId", secondPlayer, "faction", "WEAVERS"))),
                        revealEventId)
                .join();
        awaitProcessed(revealEventId, "projection.game-events");

        publish(GAME_EVENTS_TOPIC, "GameEnded", gameId, ending, endingEventId).join();
        var repeatedEndingEventId = UUID.randomUUID();
        publish(GAME_EVENTS_TOPIC, "GameEnded", gameId, ending, repeatedEndingEventId)
                .join();
        awaitProcessed(repeatedEndingEventId, "projection.game-events");

        for (var playerId : List.of(firstPlayer, secondPlayer)) {
            mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                            .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(playerId)))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.phase").value("GAME_ENDED"))
                    .andExpect(jsonPath("$.result.endReason").value("ALL_PLAYERS_ABANDONED"))
                    .andExpect(jsonPath("$.result.winners").isEmpty())
                    .andExpect(jsonPath("$.result.finalScores.length()").value(2))
                    .andExpect(jsonPath("$.result.finalScores[?(@.playerId=='" + firstPlayer + "')].objectiveMarks")
                            .value(contains(3)))
                    .andExpect(jsonPath("$.result.finalScores[?(@.playerId=='" + secondPlayer + "')].objectiveMarks")
                            .value(contains(2)))
                    .andExpect(jsonPath("$.result.revealBoundary").value("FACTIONS_AND_SCORES_PUBLIC"))
                    .andExpect(jsonPath("$.players[?(@.playerId=='" + firstPlayer + "')].faction")
                            .value(contains("PROPHETS")))
                    .andExpect(jsonPath("$.players[?(@.playerId=='" + secondPlayer + "')].faction")
                            .value(contains("WEAVERS")));
        }
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM game_terminal_final_score WHERE game_id = ?", Integer.class, gameId))
                .isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM game_terminal_winner WHERE game_id = ?", Integer.class, gameId))
                .isZero();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM processed_events WHERE event_id = ? AND consumer = ?",
                        Integer.class,
                        endingEventId,
                        "projection.game-events"))
                .isEqualTo(1);
    }

    @Test
    void nonParticipant_getState_returns404() throws Exception {
        var gameId = UUID.randomUUID();
        var participant = UUID.randomUUID();
        var stranger = UUID.randomUUID();

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(participant),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, participant);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(stranger)))))
                .andExpect(status().isNotFound());
    }

    @Test
    void gameStarted_withContractMaxLengthNames_projectsEveryPlayerUnchanged() throws Exception {
        var gameId = UUID.randomUUID();
        var player1 = UUID.randomUUID();
        var player2 = UUID.randomUUID();
        var maxName1 = "A".repeat(32);
        var maxName2 = "B".repeat(32);

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        List.of(
                                Map.<String, Object>of("playerId", player1, "playerName", maxName1),
                                Map.<String, Object>of("playerId", player2, "playerName", maxName2)),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, player1);
        awaitPlayerGameStateRowExists(gameId, player2);

        assertThat(jdbcTemplate.queryForObject(
                        "SELECT player_name FROM game_player WHERE game_id = ? AND player_id = ?",
                        String.class,
                        gameId,
                        player1))
                .isEqualTo(maxName1);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT player_name FROM game_player WHERE game_id = ? AND player_id = ?",
                        String.class,
                        gameId,
                        player2))
                .isEqualTo(maxName2);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT character_maximum_length FROM information_schema.columns "
                                + "WHERE table_name = 'game_player' AND column_name = 'player_name'",
                        Integer.class))
                .isEqualTo(32);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(player1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.players[?(@.playerId == '%s')].playerName", player1)
                        .value(contains(maxName1)))
                .andExpect(jsonPath("$.players[?(@.playerId == '%s')].playerName", player2)
                        .value(contains(maxName2)));
    }

    @Test
    void publish_keysTheProducerRecordByGameId() {
        var gameId = UUID.randomUUID();

        var sendResult = publish(
                        GAME_EVENTS_TOPIC,
                        "GameStarted",
                        gameId,
                        Map.of(
                                "gameId",
                                gameId,
                                "objectiveMarkRules",
                                Map.of("maxEras", 5, "maxMarksPerEra", 1),
                                "lobbyId",
                                UUID.randomUUID(),
                                "playerIds",
                                List.of(UUID.randomUUID(), UUID.randomUUID()),
                                "totalFactions",
                                3,
                                "deckSize",
                                30))
                .join();

        // Matches production, where game-service's binder config and timeline-service's OutboxRelay both
        // key by gameId so all of one game's events land on the same partition. Without it, this would be
        // null (no key set), not just a different value.
        assertThat(sendResult.getProducerRecord().key()).isEqualTo(gameId.toString());
    }

    @Test
    void probabilityIntel_survivesEarlyDeliveryAndReconnectWithoutLeakingOrCrossingEraBoundaries() throws Exception {
        var gameId = UUID.randomUUID();
        var scanningPlayerId = UUID.randomUUID();
        var otherPlayerId = UUID.randomUUID();
        var scannedEventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        var firstReveal = new ProbabilityStateRevealedPayload(
                gameId,
                1,
                1,
                scanningPlayerId,
                scannedEventId,
                List.of(new ProbabilityStateRevealedOutcomeState(outcomeId, 40, false, false)));

        // timeline.events may arrive before the matching game.events state on its independent consumer group.
        publish(TIMELINE_EVENTS_TOPIC, "ProbabilityStateRevealed", gameId, firstReveal);
        awaitProbabilityIntelCount(gameId, scanningPlayerId, 1, 1);

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(scanningPlayerId, otherPlayerId),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, scanningPlayerId);

        publish(
                GAME_EVENTS_TOPIC,
                "EraStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "carryOverEventIds",
                        List.of(),
                        "playerIds",
                        List.of(scanningPlayerId, otherPlayerId)));
        awaitPhase(gameId, "ERA_START");
        publishBoard(gameId, 1);

        // A later Scan result for the same viewer/event replaces the round-one snapshot.
        publish(
                TIMELINE_EVENTS_TOPIC,
                "ProbabilityStateRevealed",
                gameId,
                new ProbabilityStateRevealedPayload(
                        gameId,
                        1,
                        2,
                        scanningPlayerId,
                        scannedEventId,
                        List.of(new ProbabilityStateRevealedOutcomeState(outcomeId, 60, false, true))));
        awaitProbabilityIntelProbability(gameId, scanningPlayerId, 1, scannedEventId, 60);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(scanningPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRevealedIntel.length()").value(1))
                .andExpect(jsonPath("$.myRevealedIntel[0].kind").value("PROBABILITY"))
                .andExpect(jsonPath("$.myRevealedIntel[0].observedInRound").value(2))
                .andExpect(jsonPath("$.myRevealedIntel[0].eventId").value(scannedEventId.toString()))
                .andExpect(
                        jsonPath("$.myRevealedIntel[0].outcomes[0].probability").value(60))
                .andExpect(jsonPath("$.myRevealedIntel[0].outcomes[0].isSealed").value(true));

        // A reconnect/read must see only the caller's persisted, current-era projection.
        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(otherPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRevealedIntel").isEmpty());

        publish(
                GAME_EVENTS_TOPIC,
                "EraEnded",
                gameId,
                Map.of("gameId", gameId, "eraNumber", 1, "cascadedParadoxCount", 0, "nextEraNumber", 2));
        awaitPhase(gameId, "ERA_END");
        awaitProbabilityIntelCount(gameId, scanningPlayerId, 1, 0);

        // A late record from the completed era must not restore private intel into the next lifecycle state.
        // Waiting on processed_events for this specific eventId — not a fixed pollDelay — is what makes the
        // "still 0" assertion mean something; otherwise a consumer that just hadn't reached the message yet
        // would pass the same check for the wrong reason.
        var lateRevealEventId = UUID.randomUUID();
        publish(TIMELINE_EVENTS_TOPIC, "ProbabilityStateRevealed", gameId, firstReveal, lateRevealEventId)
                .join();
        awaitProcessed(lateRevealEventId, "projection.timeline-events");
        assertThatProbabilityIntelCount(gameId, scanningPlayerId, 1, 0);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(scanningPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRevealedIntel").isEmpty());
    }

    @Test
    void tracedInfluence_survivesReconnectWithoutLeakingClearsAtEraEndAndKeepsEmptySets() throws Exception {
        var gameId = UUID.randomUUID();
        var tracingPlayerId = UUID.randomUUID();
        var otherPlayerId = UUID.randomUUID();
        var tracedEventId = UUID.randomUUID();
        var emptyTracedEventId = UUID.randomUUID();
        var cardOnlyTracedEventId = UUID.randomUUID();
        var influencerOne = UUID.randomUUID();
        var mimicInfluencer = UUID.randomUUID();

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(tracingPlayerId, otherPlayerId),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, tracingPlayerId);

        publish(
                GAME_EVENTS_TOPIC,
                "EraStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "carryOverEventIds",
                        List.of(),
                        "playerIds",
                        List.of(tracingPlayerId, otherPlayerId)));
        awaitPhase(gameId, "ERA_START");
        publishBoard(gameId, 1);

        publish(
                GAME_EVENTS_TOPIC,
                "InfluenceTraced",
                gameId,
                new InfluenceTracedPayload(
                        gameId,
                        1,
                        1,
                        tracingPlayerId,
                        tracedEventId,
                        List.of(influencerOne, mimicInfluencer),
                        List.of(mimicInfluencer)));
        awaitInfluenceIntelCount(gameId, tracingPlayerId, 1, 1);

        publish(
                GAME_EVENTS_TOPIC,
                "InfluenceTraced",
                gameId,
                new InfluenceTracedPayload(gameId, 1, 1, tracingPlayerId, emptyTracedEventId, List.of(), List.of()));
        awaitInfluenceIntelCount(gameId, tracingPlayerId, 1, 2);

        publish(
                GAME_EVENTS_TOPIC,
                "InfluenceTraced",
                gameId,
                new InfluenceTracedPayload(
                        gameId, 1, 1, tracingPlayerId, cardOnlyTracedEventId, List.of(influencerOne), List.of()));
        awaitInfluenceIntelCount(gameId, tracingPlayerId, 1, 3);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(tracingPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRevealedIntel.length()").value(3))
                .andExpect(jsonPath("$.myRevealedIntel[*].kind").value(Matchers.everyItem(Matchers.is("INFLUENCE"))))
                .andExpect(jsonPath("$.myRevealedIntel[*].eventId")
                        .value(Matchers.containsInAnyOrder(
                                tracedEventId.toString(),
                                emptyTracedEventId.toString(),
                                cardOnlyTracedEventId.toString())))
                .andExpect(jsonPath("$.myRevealedIntel[?(@.eventId == '%s')].influencerPlayerIds[*]", tracedEventId)
                        .value(Matchers.containsInAnyOrder(influencerOne.toString(), mimicInfluencer.toString())))
                .andExpect(
                        jsonPath("$.myRevealedIntel[?(@.eventId == '%s')].mimicInfluencerPlayerIds[*]", tracedEventId)
                                .value(Matchers.contains(mimicInfluencer.toString())))
                .andExpect(jsonPath(
                                "$.myRevealedIntel[?(@.eventId == '%s')].influencerPlayerIds[*]", cardOnlyTracedEventId)
                        .value(Matchers.contains(influencerOne.toString())))
                .andExpect(jsonPath(
                                "$.myRevealedIntel[?(@.eventId == '%s')].mimicInfluencerPlayerIds",
                                cardOnlyTracedEventId)
                        .value(Matchers.contains(Matchers.empty())))
                .andExpect(jsonPath("$.myRevealedIntel[?(@.eventId == '%s')].influencerPlayerIds", emptyTracedEventId)
                        .value(Matchers.contains(Matchers.empty())))
                .andExpect(
                        jsonPath("$.myRevealedIntel[?(@.eventId == '%s')].mimicInfluencerPlayerIds", emptyTracedEventId)
                                .value(Matchers.contains(Matchers.empty())));

        assertThatInfluenceIntelInfluencers(gameId, tracingPlayerId, 1, tracedEventId, 2);
        assertThatInfluenceIntelInfluencers(gameId, tracingPlayerId, 1, emptyTracedEventId, 0);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(otherPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRevealedIntel").isEmpty());

        publish(
                GAME_EVENTS_TOPIC,
                "EraEnded",
                gameId,
                Map.of("gameId", gameId, "eraNumber", 1, "cascadedParadoxCount", 0, "nextEraNumber", 2));
        awaitPhase(gameId, "ERA_END");
        awaitInfluenceIntelCount(gameId, tracingPlayerId, 1, 0);

        var lateRevealEventId = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "InfluenceTraced",
                        gameId,
                        new InfluenceTracedPayload(
                                gameId, 1, 1, tracingPlayerId, tracedEventId, List.of(influencerOne), List.of()),
                        lateRevealEventId)
                .join();
        awaitProcessed(lateRevealEventId, "projection.game-events");
        assertThatInfluenceIntelCount(gameId, tracingPlayerId, 1, 0);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(tracingPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRevealedIntel").isEmpty());
    }

    @Test
    void interceptedHandCard_survivesReconnectWithoutLeakingClearsAtEraEndAndLeavesTargetHandIntact() throws Exception {
        var gameId = UUID.randomUUID();
        var interceptingPlayerId = UUID.randomUUID();
        var targetPlayerId = UUID.randomUUID();
        var otherPlayerId = UUID.randomUUID();
        var revealedCardInstanceId = UUID.randomUUID();
        var targetCardOne = UUID.randomUUID();
        var targetCardTwo = UUID.randomUUID();

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(interceptingPlayerId, targetPlayerId, otherPlayerId),
                        "totalFactions",
                        3,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, interceptingPlayerId);

        publish(
                GAME_EVENTS_TOPIC,
                "EraStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "carryOverEventIds",
                        List.of(),
                        "playerIds",
                        List.of(interceptingPlayerId, targetPlayerId, otherPlayerId)));
        awaitPhase(gameId, "ERA_START");
        publishBoard(gameId, 1);

        publish(
                GAME_EVENTS_TOPIC,
                "HandSelected",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "eraNumber",
                        1,
                        "playerId",
                        targetPlayerId,
                        "selectionOrigin",
                        "PLAYER",
                        "cards",
                        List.of(
                                dealtCard(targetCardOne, "PUSH", "II", 1),
                                dealtCard(targetCardTwo, "SWING", "III", 2),
                                dealtCard(UUID.randomUUID(), "SCAN", "I", 3),
                                dealtCard(UUID.randomUUID(), "TRACE", "I", 4),
                                dealtCard(UUID.randomUUID(), "JAM", "I", 5))));
        awaitMyHandSize(gameId, targetPlayerId, 5);

        publish(
                GAME_EVENTS_TOPIC,
                "HandCardIntercepted",
                gameId,
                new HandCardInterceptedPayload(
                        gameId,
                        1,
                        1,
                        interceptingPlayerId,
                        targetPlayerId,
                        List.of(new InterceptedHandCard(revealedCardInstanceId, CardType.SWING, CardGrade.III))));
        awaitHandCardIntelCount(gameId, interceptingPlayerId, 1, 1);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(interceptingPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRevealedIntel.length()").value(1))
                .andExpect(jsonPath("$.myRevealedIntel[0].kind").value("HAND_CARD"))
                .andExpect(jsonPath("$.myRevealedIntel[0].observedInRound").value(1))
                .andExpect(jsonPath("$.myRevealedIntel[0].eventId").value(targetPlayerId.toString()))
                .andExpect(jsonPath("$.myRevealedIntel[0].targetPlayerId").value(targetPlayerId.toString()))
                .andExpect(
                        jsonPath("$.myRevealedIntel[0].revealedCards.length()").value(1))
                .andExpect(jsonPath("$.myRevealedIntel[0].revealedCards[0].cardInstanceId")
                        .value(revealedCardInstanceId.toString()))
                .andExpect(jsonPath("$.myRevealedIntel[0].revealedCards[0].cardType")
                        .value("SWING"))
                .andExpect(
                        jsonPath("$.myRevealedIntel[0].revealedCards[0].grade").value("III"));

        assertThatHandCardIntelCardCount(gameId, interceptingPlayerId, 1, targetPlayerId, 1);

        // The observed hand is never mutated by the reveal, and no other session learns anything.
        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(targetPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRevealedIntel").isEmpty())
                .andExpect(jsonPath("$.myHand.length()").value(5));

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(otherPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRevealedIntel").isEmpty());

        publish(
                GAME_EVENTS_TOPIC,
                "EraEnded",
                gameId,
                Map.of("gameId", gameId, "eraNumber", 1, "cascadedParadoxCount", 0, "nextEraNumber", 2));
        awaitPhase(gameId, "ERA_END");
        awaitHandCardIntelCount(gameId, interceptingPlayerId, 1, 0);

        var lateRevealEventId = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "HandCardIntercepted",
                        gameId,
                        new HandCardInterceptedPayload(
                                gameId,
                                1,
                                1,
                                interceptingPlayerId,
                                targetPlayerId,
                                List.of(new InterceptedHandCard(UUID.randomUUID(), CardType.PUSH, CardGrade.II))),
                        lateRevealEventId)
                .join();
        awaitProcessed(lateRevealEventId, "projection.game-events");
        assertThatHandCardIntelCount(gameId, interceptingPlayerId, 1, 0);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(interceptingPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRevealedIntel").isEmpty());
    }

    @Test
    void foresightPreview_isRecoverableOnlyByTheForetellerIgnoresRedeliveryAndExpiresWithItsEra() throws Exception {
        var gameId = UUID.randomUUID();
        var prophetId = UUID.randomUUID();
        var otherPlayerId = UUID.randomUUID();
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();

        publish(
                GAME_EVENTS_TOPIC,
                "GameStarted",
                gameId,
                Map.of(
                        "gameId",
                        gameId,
                        "objectiveMarkRules",
                        Map.of("maxEras", 5, "maxMarksPerEra", 1),
                        "lobbyId",
                        UUID.randomUUID(),
                        "players",
                        roster(prophetId, otherPlayerId),
                        "totalFactions",
                        2,
                        "deckSize",
                        30));
        awaitPlayerGameStateRowExists(gameId, prophetId);
        publish(GAME_EVENTS_TOPIC, "EraStarted", gameId, eraStarted(gameId, 1, prophetId, otherPlayerId));
        awaitEraAndPhase(gameId, 1, "ERA_START");
        publishBoard(gameId, 1);

        var revealEventId = UUID.randomUUID();
        var reveal = new ForesightRevealedPayload(
                gameId,
                1,
                prophetId,
                2,
                List.of(
                        new ForesightRevealedEvent(
                                firstEventId,
                                "Collapse",
                                List.of(new ForesightRevealedOutcome(outcomeId, null, "Falls", 60))),
                        new ForesightRevealedEvent(secondEventId, "Rise", List.of())),
                null);
        publish(GAME_EVENTS_TOPIC, "ForesightRevealed", gameId, reveal, revealEventId)
                .join();
        awaitProcessed(revealEventId, "projection.game-events");

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(prophetId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myForesightPreview.nextEraNumber").value(2))
                .andExpect(jsonPath("$.myForesightPreview.revealedEvents[*].catalogEventId")
                        .value(contains(firstEventId.toString(), secondEventId.toString())))
                .andExpect(
                        jsonPath("$.myForesightPreview.revealedEvents[0].title").value("Collapse"))
                .andExpect(jsonPath("$.myForesightPreview.revealedEvents[0].outcomes[0].catalogOutcomeId")
                        .value(outcomeId.toString()))
                .andExpect(jsonPath("$.myForesightPreview.revealedEvents[0].outcomes[0].description")
                        .value("Falls"))
                .andExpect(jsonPath("$.myForesightPreview.revealedEvents[0].outcomes[0].initialProbability")
                        .value(60))
                .andExpect(jsonPath("$.myForesightPreview.emptyReason").value(nullValue()));

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(otherPlayerId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myForesightPreview").value(nullValue()))
                .andExpect(jsonPath("$.myRevealedIntel").isEmpty());

        // A redelivered record is discarded by its claim; the later same-game record proves it was handled.
        publish(GAME_EVENTS_TOPIC, "ForesightRevealed", gameId, reveal, revealEventId);
        var sentinelEventId = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "PlayerDisconnected",
                        gameId,
                        Map.of("gameId", gameId, "playerId", otherPlayerId),
                        sentinelEventId)
                .join();
        awaitProcessed(sentinelEventId, "projection.game-events");
        assertThatForesightPreviewCount(gameId, prophetId, 1, 1);

        publish(
                GAME_EVENTS_TOPIC,
                "EraEnded",
                gameId,
                Map.of("gameId", gameId, "eraNumber", 1, "cascadedParadoxCount", 0, "nextEraNumber", 2));
        awaitPhase(gameId, "ERA_END");
        assertThatForesightPreviewCount(gameId, prophetId, 1, 0);
        publish(GAME_EVENTS_TOPIC, "EraStarted", gameId, eraStarted(gameId, 2, prophetId, otherPlayerId));
        awaitEraAndPhase(gameId, 2, "ERA_START");
        publishBoard(gameId, 2);

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(prophetId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myForesightPreview").value(nullValue()));

        var finalEraRevealId = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "ForesightRevealed",
                        gameId,
                        new ForesightRevealedPayload(gameId, 2, prophetId, 3, List.of(), "FINAL_ERA"),
                        finalEraRevealId)
                .join();
        awaitProcessed(finalEraRevealId, "projection.game-events");

        mockMvc.perform(get("/api/v1/games/{gameId}/state", gameId)
                        .with(authentication(new PlayerAuthenticationToken(new PlayerPrincipal(prophetId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myForesightPreview.revealedEvents").isEmpty())
                .andExpect(jsonPath("$.myForesightPreview.emptyReason").value("FINAL_ERA"));
    }

    // game.events and timeline.events are independent consumer groups with no ordering guarantee between
    // them, so EraEnded and a same-era ProbabilityStateRevealed genuinely race on separate threads here —
    // this isn't simulated. Repeated across fresh games to actually exercise both interleavings rather than
    // relying on one lucky scheduling.
    @Test
    void probabilityIntel_racingEraEndAndReveal_neverLeavesAnOrphanedRowEitherWay() {
        for (var i = 0; i < 20; i++) {
            var gameId = UUID.randomUUID();
            var playerId = UUID.randomUUID();
            var eventId = UUID.randomUUID();
            var outcomeId = UUID.randomUUID();
            jdbcTemplate.update(
                    "INSERT INTO game_projection (game_id, era_number, phase) VALUES (?, ?, ?)",
                    gameId,
                    1,
                    "ACTION_ROUND_3");
            var reveal = new ProbabilityStateRevealedPayload(
                    gameId,
                    1,
                    3,
                    playerId,
                    eventId,
                    List.of(new ProbabilityStateRevealedOutcomeState(outcomeId, 50, false, false)));

            var eraEndedEventId = UUID.randomUUID();
            var revealEventId = UUID.randomUUID();
            var eraEndedSend = publish(
                    GAME_EVENTS_TOPIC,
                    "EraEnded",
                    gameId,
                    Map.of("gameId", gameId, "eraNumber", 1, "cascadedParadoxCount", 0, "nextEraNumber", 2),
                    eraEndedEventId);
            var revealSend = publish(TIMELINE_EVENTS_TOPIC, "ProbabilityStateRevealed", gameId, reveal, revealEventId);
            CompletableFuture.allOf(eraEndedSend, revealSend).join();

            // The race itself already happened for real inside Postgres by the time both sends return —
            // waiting on processed_events for each specific eventId (not a polling window on the outcome)
            // just makes the final check deterministic instead of a timing guess.
            awaitProcessed(eraEndedEventId, "projection.game-events");
            awaitProcessed(revealEventId, "projection.timeline-events");

            assertThat(jdbcTemplate.queryForObject(
                            "SELECT phase FROM game_projection WHERE game_id = ?", String.class, gameId))
                    .isEqualTo("ERA_END");
            assertThatProbabilityIntelCount(gameId, playerId, 1, 0);
        }
    }

    // Real cross-topic delayed delivery, not a mock: EraEnded lands and settles first, then a paradox event
    // for the era it just closed arrives afterward on timeline.events' own consumer thread. isPastOrTerminalEra
    // rejects it for all three paradox entry points identically (unit-tested individually); this proves the
    // wiring end-to-end for one of them. Waiting on processed_events for the paradox event's own eventId,
    // rather than a fixed pollDelay, is what makes the final phase assertion mean something — otherwise a
    // consumer that simply hadn't gotten to the message yet would pass the same assertion for the wrong reason.
    @Test
    void paradoxResolutionPhaseStarted_arrivingAfterEraAlreadyEnded_doesNotReopenTheClosedEra() {
        var gameId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO game_projection (game_id, era_number, phase) VALUES (?, ?, ?)",
                gameId,
                1,
                "ACTION_ROUND_3");

        var eraEndedEventId = UUID.randomUUID();
        publish(
                        GAME_EVENTS_TOPIC,
                        "EraEnded",
                        gameId,
                        Map.of("gameId", gameId, "eraNumber", 1, "cascadedParadoxCount", 0, "nextEraNumber", 2),
                        eraEndedEventId)
                .join();
        awaitProcessed(eraEndedEventId, "projection.game-events");
        awaitPhase(gameId, "ERA_END");

        var delayedParadoxEventId = UUID.randomUUID();
        publish(
                        TIMELINE_EVENTS_TOPIC,
                        "ParadoxResolutionPhaseStarted",
                        gameId,
                        Map.of(
                                "gameId",
                                gameId,
                                "eraNumber",
                                1,
                                "paradoxIds",
                                List.of(UUID.randomUUID()),
                                "timerSeconds",
                                60),
                        delayedParadoxEventId)
                .join();
        awaitProcessed(delayedParadoxEventId, "projection.timeline-events");

        assertThat(jdbcTemplate.queryForObject(
                        "SELECT phase FROM game_projection WHERE game_id = ?", String.class, gameId))
                .isEqualTo("ERA_END");
    }

    private static Map<String, Object> detectedParadox(
            UUID paradoxId, String type, UUID affectedEventId, UUID affectedOutcomeId) {
        return Map.of(
                "paradoxId",
                paradoxId,
                "type",
                type,
                "affectedEventId",
                affectedEventId,
                "affectedOutcomeIds",
                List.of(affectedOutcomeId),
                "description",
                type);
    }

    private void publishBoard(UUID gameId, int era) {
        var draw = eventsDrawn(gameId, era, drawn(UUID.randomUUID(), "FRESH"));
        var id = UUID.randomUUID();
        publish(GAME_EVENTS_TOPIC, "EventsDrawn", gameId, draw, id).join();
        awaitProcessed(id, "projection.game-events");
        publishOpening(gameId, draw);
    }

    private void publishOpening(UUID gameId, int era, UUID event, UUID outcome, int weight) {
        publishOpening(
                gameId,
                eventsDrawn(
                        gameId,
                        era,
                        Map.of(
                                "eventId",
                                event,
                                "outcomes",
                                List.of(Map.of("outcomeId", outcome, "initialProbability", weight)))));
    }

    private void publishOpening(UUID gameId, Map<String, Object> draw) {
        var events = objectMapper
                .valueToTree(draw)
                .path("events")
                .valueStream()
                .map(event -> Map.of(
                        "eventId", event.path("eventId").asString(),
                        "outcomes",
                                event.path("outcomes")
                                        .valueStream()
                                        .map(outcome -> Map.of(
                                                "outcomeId",
                                                outcome.path("outcomeId").asString(),
                                                "weight",
                                                outcome.path("initialProbability")
                                                        .asInt(),
                                                "eligible",
                                                true))
                                        .toList()))
                .toList();
        var id = UUID.randomUUID();
        publish(
                        TIMELINE_EVENTS_TOPIC,
                        "EraOpeningPublished",
                        gameId,
                        Map.of("gameId", gameId, "eraNumber", draw.get("eraNumber"), "events", events),
                        id)
                .join();
        awaitProcessed(id, "projection.timeline-events");
    }

    private static Map<String, Object> dealtCard(UUID cardInstanceId, String cardType, String grade, int dealSlot) {
        return Map.of("cardInstanceId", cardInstanceId, "cardType", cardType, "grade", grade, "dealSlot", dealSlot);
    }

    private CompletableFuture<SendResult<Object, Object>> publish(
            String topic, String eventType, UUID gameId, Object payload) {
        return publish(topic, eventType, gameId, payload, UUID.randomUUID());
    }

    private CompletableFuture<SendResult<Object, Object>> publish(
            String topic, String eventType, UUID gameId, Object payload, UUID eventId) {
        // Producer value-serializer is ByteArraySerializer (pairs with the consumer-side
        // ByteArrayDeserializer), so the payload must already be JSON bytes, not a raw Map.
        // Keyed by gameId to match production, where game-service's binder config and timeline-service's
        // OutboxRelay both do the same -- without a key, Kafka's default partitioner spreads a single
        // game's events across partitions with no ordering guarantee between them.
        Message<Object> event = MessageBuilder.withPayload((Object) objectMapper.writeValueAsBytes(payload))
                .setHeader("eventId", eventId.toString())
                .setHeader("aggregateId", gameId.toString())
                .setHeader("aggregateType", "Game")
                .setHeader("gameId", gameId.toString())
                .setHeader("occurredAt", Instant.now().toString())
                .setHeader("version", "1")
                .setHeader("eventType", eventType)
                .build();
        var producerRecord = new ProducerRecord<Object, Object>(topic, null, gameId.toString(), event.getPayload());
        HEADER_MAPPER.fromHeaders(event.getHeaders(), producerRecord.headers());
        return kafkaTemplate.send(producerRecord);
    }

    // Proves the consumer actually finished handling this specific message, not just that KafkaTemplate
    // acked the send or that a fixed delay has elapsed — either of those lets a not-yet-processed message
    // pass an assertion that happens to already be true for an unrelated reason.
    private void awaitProcessed(UUID eventId, String consumer) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForObject(
                                "SELECT COUNT(*) FROM processed_events WHERE event_id = ? AND consumer = ?",
                                Integer.class,
                                eventId,
                                consumer))
                        .isEqualTo(1));
    }

    private void awaitPlayerGameStateRowExists(UUID gameId, UUID playerId) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForObject(
                                "SELECT COUNT(*) FROM player_game_state WHERE game_id = ? AND player_id = ?",
                                Integer.class,
                                gameId,
                                playerId))
                        .isPositive());
    }

    private void awaitMyFaction(UUID gameId, UUID playerId, String faction) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForObject(
                                "SELECT my_faction FROM player_game_state WHERE game_id = ? AND player_id = ?",
                                String.class,
                                gameId,
                                playerId))
                        .isEqualTo(faction));
    }

    private void awaitJammedUntilRound(UUID gameId, UUID playerId, int jammedUntilRound) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForObject(
                                "SELECT jammed_until_round FROM player_game_state WHERE game_id = ? AND player_id = ?",
                                Integer.class,
                                gameId,
                                playerId))
                        .isEqualTo(jammedUntilRound));
    }

    private void awaitLastRoundSummary(UUID gameId, int roundNumber) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForObject(
                                "SELECT last_round_summary_round_number FROM game_projection WHERE game_id = ?",
                                Integer.class,
                                gameId))
                        .isEqualTo(roundNumber));
    }

    private void awaitMyHandSize(UUID gameId, UUID playerId, int size) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            var stateId = jdbcTemplate.queryForObject(
                    "SELECT id FROM player_game_state WHERE game_id = ? AND player_id = ?",
                    UUID.class,
                    gameId,
                    playerId);
            var count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM player_game_state_hand_card WHERE player_game_state_id = ?",
                    Integer.class,
                    stateId);
            assertThat(count).isEqualTo(size);
        });
    }

    private void awaitPendingHandSelectionCardCount(UUID gameId, UUID playerId, int size) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            var stateId = jdbcTemplate.queryForObject(
                    "SELECT id FROM player_game_state WHERE game_id = ? AND player_id = ?",
                    UUID.class,
                    gameId,
                    playerId);
            var count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM player_game_state_pending_hand_card WHERE player_game_state_id = ?",
                    Integer.class,
                    stateId);
            assertThat(count).isEqualTo(size);
        });
    }

    private void awaitPhase(UUID gameId, String phase) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForObject(
                                "SELECT phase FROM game_projection WHERE game_id = ?", String.class, gameId))
                        .isEqualTo(phase));
    }

    private void awaitEraAndPhase(UUID gameId, int eraNumber, String phase) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            var state =
                    jdbcTemplate.queryForMap("SELECT era_number, phase FROM game_projection WHERE game_id = ?", gameId);
            assertThat(state).containsEntry("era_number", eraNumber);
            assertThat(state).containsEntry("phase", phase);
        });
    }

    private void awaitPendingParadoxCount(UUID gameId, int count) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForObject(
                                "SELECT COUNT(*) FROM game_projection_pending_paradox WHERE game_projection_id = ?",
                                Integer.class,
                                gameId))
                        .isEqualTo(count));
    }

    private void awaitActiveEventRemoved(UUID gameId, UUID eventId) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForObject(
                                "SELECT COUNT(*) FROM game_active_event WHERE game_id = ? AND event_id = ?",
                                Integer.class,
                                gameId,
                                eventId))
                        .isZero());
    }

    private void awaitActiveEventExists(UUID gameId, UUID eventId) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForObject(
                                "SELECT COUNT(*) FROM game_active_event WHERE game_id = ? AND event_id = ?",
                                Integer.class,
                                gameId,
                                eventId))
                        .isEqualTo(1));
    }

    private void awaitProbabilityIntelCount(UUID gameId, UUID playerId, int eraNumber, int expected) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThatProbabilityIntelCount(gameId, playerId, eraNumber, expected));
    }

    private void assertThatProbabilityIntelCount(UUID gameId, UUID playerId, int eraNumber, int expected) {
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM revealed_probability_intel "
                                + "WHERE game_id = ? AND player_id = ? AND era_number = ?",
                        Integer.class,
                        gameId,
                        playerId,
                        eraNumber))
                .isEqualTo(expected);
    }

    private void awaitInfluenceIntelCount(UUID gameId, UUID playerId, int eraNumber, int expected) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThatInfluenceIntelCount(gameId, playerId, eraNumber, expected));
    }

    private void assertThatInfluenceIntelCount(UUID gameId, UUID playerId, int eraNumber, int expected) {
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM revealed_influence_intel "
                                + "WHERE game_id = ? AND player_id = ? AND era_number = ?",
                        Integer.class,
                        gameId,
                        playerId,
                        eraNumber))
                .isEqualTo(expected);
    }

    private void assertThatForesightPreviewCount(UUID gameId, UUID playerId, int eraNumber, int expected) {
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM foresight_preview WHERE game_id = ? AND player_id = ? AND era_number = ?",
                        Integer.class,
                        gameId,
                        playerId,
                        eraNumber))
                .isEqualTo(expected);
    }

    private static Map<String, Object> eraStarted(UUID gameId, int eraNumber, UUID... playerIds) {
        return Map.of(
                "gameId",
                gameId,
                "eraNumber",
                eraNumber,
                "carryOverEventIds",
                List.of(),
                "playerIds",
                List.of(playerIds));
    }

    private void awaitHandCardIntelCount(UUID gameId, UUID playerId, int eraNumber, int expected) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThatHandCardIntelCount(gameId, playerId, eraNumber, expected));
    }

    private void assertThatHandCardIntelCount(UUID gameId, UUID playerId, int eraNumber, int expected) {
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM revealed_hand_card_intel "
                                + "WHERE game_id = ? AND player_id = ? AND era_number = ?",
                        Integer.class,
                        gameId,
                        playerId,
                        eraNumber))
                .isEqualTo(expected);
    }

    private void assertThatHandCardIntelCardCount(
            UUID gameId, UUID playerId, int eraNumber, UUID targetPlayerId, int expectedCount) {
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT jsonb_array_length(revealed_cards) FROM revealed_hand_card_intel "
                                + "WHERE game_id = ? AND player_id = ? AND era_number = ? AND event_id = ?",
                        Integer.class,
                        gameId,
                        playerId,
                        eraNumber,
                        targetPlayerId))
                .isEqualTo(expectedCount);
    }

    private void assertThatInfluenceIntelInfluencers(
            UUID gameId, UUID playerId, int eraNumber, UUID eventId, int expectedCount) {
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT jsonb_array_length(influencer_player_ids) FROM revealed_influence_intel "
                                + "WHERE game_id = ? AND player_id = ? AND era_number = ? AND event_id = ?",
                        Integer.class,
                        gameId,
                        playerId,
                        eraNumber,
                        eventId))
                .isEqualTo(expectedCount);
    }

    private void awaitChainState(UUID gameId, String status, int length) {
        // COUNT + assertion, not queryForMap: a missing row must retry for 30s like every other await
        // helper here. queryForMap throws EmptyResultDataAccessException, which untilAsserted does not
        // retry, so a slow consumer would fail this instantly instead of waiting.
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(jdbcTemplate.queryForObject(
                                "SELECT COUNT(*) FROM game_chain_projection "
                                        + "WHERE game_id = ? AND status = ? AND length = ?",
                                Integer.class,
                                gameId,
                                status,
                                length))
                        .isEqualTo(1));
    }

    private void awaitProbabilityIntelProbability(
            UUID gameId, UUID playerId, int eraNumber, UUID eventId, int expectedProbability) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            var probability = jdbcTemplate.queryForObject(
                    "SELECT (outcomes -> 0 ->> 'probability')::integer FROM revealed_probability_intel "
                            + "WHERE game_id = ? AND player_id = ? AND era_number = ? AND event_id = ?",
                    Integer.class,
                    gameId,
                    playerId,
                    eraNumber,
                    eventId);
            assertThat(probability).isEqualTo(expectedProbability);
        });
    }

    private static List<Map<String, Object>> roster(UUID... playerIds) {
        return IntStream.range(0, playerIds.length)
                .mapToObj(seat ->
                        Map.<String, Object>of("playerId", playerIds[seat], "playerName", "Player " + (seat + 1)))
                .toList();
    }
}
