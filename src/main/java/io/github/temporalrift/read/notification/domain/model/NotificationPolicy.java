package io.github.temporalrift.read.notification.domain.model;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.NullNode;
import tools.jackson.databind.node.ObjectNode;

public final class NotificationPolicy {

    private static final String ROUND_MODE_SELECTED = "RoundActionModeSelected";
    private static final String ROUND_PARTICIPANT_READY = "RoundParticipantReady";
    private static final String GAME_ID_FIELD = "gameId";
    private static final String ERA_NUMBER_FIELD = "eraNumber";
    private static final String PLAYER_ID_FIELD = "playerId";
    private static final String MARKS_FIELD = "marks";
    private static final String MARKS_BANKED = "ObjectiveMarksBanked";
    private static final String CARRY_FORWARD_PROBABILITY_STATE_FIELD = "carryForwardProbabilityState";

    // Chain events carry the acting player's id, which would identify the Weavers faction holder before
    // FactionRevealed since only one player per game can hold it — these fields never reach a client.
    // ChainBroken also strips its retired pre-5.0 fields: a retained or replayed record from the previous
    // contract revision can still arrive with those names, and the notification path forwards the raw
    // payload without schema validation.
    private static final Map<String, Set<String>> IDENTITY_REDACTIONS = Map.of(
            "ChainLinkThreaded", Set.of(PLAYER_ID_FIELD),
            "ChainLinkAdded", Set.of(PLAYER_ID_FIELD),
            "ChainReAnchored", Set.of(PLAYER_ID_FIELD),
            "ChainCompleted", Set.of(PLAYER_ID_FIELD),
            "ChainBroken", Set.of(PLAYER_ID_FIELD, "brokenByPlayerId", "targetPlayerId"),
            "ChainLinkInvalidated", Set.of(PLAYER_ID_FIELD));

    private static final Set<String> TARGETED = Set.of(
            "FactionAssigned",
            "HandDealt",
            "HandSelected",
            "ProbabilityStateRevealed",
            "InfluenceTraced",
            "HandCardIntercepted",
            "ForesightRevealed",
            "PlayerJammed",
            "SpecialActionAvailabilityReported",
            "ThreadRejected",
            "SpecialRejected",
            "ChainProtectionArmed",
            "ChainProtectionConsumed");
    private static final Set<String> BROADCAST = Set.of(
            "LobbyCreated",
            "PlayerJoinedLobby",
            "PlayerLeftLobby",
            "HostTransferred",
            "LobbyClosed",
            "FactionsDrawn",
            "GameStarted",
            "GameStartFailed",
            "GameStartCancelled",
            "PlayerDisconnected",
            "PlayerAbandoned",
            "EraStarted",
            "EventsDrawn",
            "ActionRoundStarted",
            ROUND_MODE_SELECTED,
            ROUND_PARTICIPANT_READY,
            "ActivistDeclarationRecorded",
            "ExposeSignatureRevealed",
            "ExposeBehaviorChanged",
            "ActionRoundTimerExpired",
            "PlayerSkipped",
            "ActionRoundClosed",
            "RoundSummaryPublished",
            "ResolutionStarted",
            "AdjustedBandsPublished",
            "ParadoxDetected",
            "ParadoxResolutionPhaseStarted",
            "ParadoxResolved",
            "ParadoxCascaded",
            "OutcomeApplied",
            MARKS_BANKED,
            "EraEnded",
            "WinConditionMet",
            "TimelineCollapsed",
            "TimelineStabilized",
            "EraFailed",
            "GameEndedAbnormally",
            "GameEnded",
            "FactionRevealed",
            "ChainLinkThreaded",
            "ChainLinkAdded",
            "ChainReAnchored",
            "ChainCompleted",
            "ChainBroken",
            "ChainLinkInvalidated");

    public Delivery deliveryFor(String eventType) {
        if (TARGETED.contains(eventType)) {
            return Delivery.TARGETED;
        }
        return BROADCAST.contains(eventType) ? Delivery.BROADCAST : Delivery.NEVER;
    }

    /** Payload field names to strip before delivery, empty when the event type carries no identity to redact. */
    public Set<String> identityFieldsToRedact(String eventType) {
        return IDENTITY_REDACTIONS.getOrDefault(eventType, Set.of());
    }

    /** Returns the event's safe public view without mutating the consumed payload. */
    public JsonNode publicPayloadFor(String eventType, JsonNode payload) {
        if (MARKS_BANKED.equals(eventType)) {
            return payload instanceof ObjectNode object ? publicMarks(object.deepCopy()) : NullNode.getInstance();
        }
        if (!(payload instanceof ObjectNode objectPayload)) {
            return ROUND_MODE_SELECTED.equals(eventType) || ROUND_PARTICIPANT_READY.equals(eventType)
                    ? NullNode.getInstance()
                    : payload.deepCopy();
        }
        var publicPayload = objectPayload.deepCopy();
        identityFieldsToRedact(eventType).forEach(publicPayload::remove);
        if (ROUND_PARTICIPANT_READY.equals(eventType)) {
            publicPayload.retain(GAME_ID_FIELD, ERA_NUMBER_FIELD, "roundNumber", PLAYER_ID_FIELD);
            removeContainers(publicPayload, GAME_ID_FIELD, ERA_NUMBER_FIELD, "roundNumber", PLAYER_ID_FIELD);
        }
        if (ROUND_MODE_SELECTED.equals(eventType)) {
            publicPayload.retain(GAME_ID_FIELD, "actionMode");
            removeContainers(publicPayload, GAME_ID_FIELD, "actionMode");
        }
        if ("ParadoxCascaded".equals(eventType)) {
            publicPayload.remove(CARRY_FORWARD_PROBABILITY_STATE_FIELD);
        }
        return publicPayload;
    }

    private static JsonNode publicMarks(ObjectNode payload) {
        payload.retain(GAME_ID_FIELD, ERA_NUMBER_FIELD, MARKS_FIELD);
        removeContainers(payload, GAME_ID_FIELD, ERA_NUMBER_FIELD);
        if (!(payload.get(MARKS_FIELD) instanceof ArrayNode marks) || marks.isEmpty()) {
            return NullNode.getInstance();
        }
        var players = new HashSet<UUID>();
        for (var entry : marks) {
            if (!(entry instanceof ObjectNode mark) || !validMark(mark, players)) {
                return NullNode.getInstance();
            }
            mark.retain(PLAYER_ID_FIELD, "delta", "total");
        }
        return payload;
    }

    private static boolean validMark(ObjectNode mark, Set<UUID> players) {
        if (!mark.path(PLAYER_ID_FIELD).isString()
                || !mark.path("delta").isIntegralNumber()
                || !mark.path("total").isIntegralNumber()) {
            return false;
        }
        try {
            return players.add(UUID.fromString(mark.path(PLAYER_ID_FIELD).asText()));
        } catch (IllegalArgumentException _) {
            return false;
        }
    }

    private static void removeContainers(ObjectNode node, String... fields) {
        for (var field : fields) {
            var value = node.get(field);
            if (value instanceof ObjectNode || value instanceof ArrayNode) {
                node.remove(field);
            }
        }
    }

    public enum Delivery {
        BROADCAST,
        TARGETED,
        NEVER
    }
}
