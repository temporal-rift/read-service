package io.github.temporalrift.read.notification.domain.model;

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
    private static final String UPDATES_FIELD = "updates";
    private static final String FACTION_FIELD = "faction";
    private static final String REASON_FIELD = "reason";
    private static final String SUPPRESSED_BY_FIELD = "suppressedBy";
    private static final String STANDINGS_FIELD = "standings";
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
            "ScoresUpdated",
            "EraStandingsUpdated",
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
        if ("ScoresUpdated".equals(eventType)) {
            return scoresUpdatedFor(payload, null);
        }
        if ("EraStandingsUpdated".equals(eventType)) {
            return payload instanceof ObjectNode objectPayload
                    ? publicStandings(objectPayload.deepCopy())
                    : NullNode.getInstance();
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

    private static ObjectNode publicStandings(ObjectNode payload) {
        payload.retain(GAME_ID_FIELD, ERA_NUMBER_FIELD, STANDINGS_FIELD);
        removeContainers(payload, GAME_ID_FIELD, ERA_NUMBER_FIELD);
        if (payload.get(STANDINGS_FIELD) instanceof ArrayNode standings) {
            for (var index = 0; index < standings.size(); index++) {
                if (standings.get(index) instanceof ObjectNode standing) {
                    standing.retain(PLAYER_ID_FIELD, "eraScore", "eligible", "eraAward", "matchPoints");
                    removeContainers(standing, PLAYER_ID_FIELD, "eraScore", "eligible");
                    retainFraction(standing, "eraAward");
                    retainFraction(standing, "matchPoints");
                } else {
                    standings.setNull(index);
                }
            }
        } else {
            payload.remove(STANDINGS_FIELD);
        }
        return payload;
    }

    private static void retainFraction(ObjectNode standing, String field) {
        if (standing.get(field) instanceof ObjectNode fraction) {
            fraction.retain("numerator", "denominator");
            removeContainers(fraction, "numerator", "denominator");
        } else {
            standing.remove(field);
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

    /**
     * Reshapes a ScoresUpdated payload for one viewer: an {@code updates} entry keeps its {@code faction},
     * {@code reason} and {@code suppressedBy} only when it belongs to {@code viewerPlayerId}; every other entry has
     * all three stripped so a hidden faction never leaks through score history. Payloads without an
     * {@code updates} array pass through unchanged.
     */
    public JsonNode scoresUpdatedFor(JsonNode payload, UUID viewerPlayerId) {
        var view = payload.deepCopy();
        if (view instanceof ObjectNode objectPayload && objectPayload.get(UPDATES_FIELD) instanceof ArrayNode updates) {
            updates.forEach(update -> {
                if (update instanceof ObjectNode entry && !belongsTo(entry, viewerPlayerId)) {
                    // The credited reason identifies the faction just as the suppressed reason does.
                    entry.remove(Set.of(FACTION_FIELD, REASON_FIELD, SUPPRESSED_BY_FIELD));
                }
            });
        }
        return view;
    }

    private static boolean belongsTo(ObjectNode update, UUID viewerPlayerId) {
        var playerId = update.get(PLAYER_ID_FIELD);
        return viewerPlayerId != null
                && playerId != null
                && playerId.isString()
                && viewerPlayerId.toString().equalsIgnoreCase(playerId.asText());
    }

    public enum Delivery {
        BROADCAST,
        TARGETED,
        NEVER
    }
}
