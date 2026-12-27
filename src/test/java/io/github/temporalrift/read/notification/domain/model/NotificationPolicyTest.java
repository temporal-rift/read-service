package io.github.temporalrift.read.notification.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class NotificationPolicyTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final NotificationPolicy policy = new NotificationPolicy();

    @Test
    void malformedRoundFactsDoNotExposeNonObjectPayloads() {
        var payload = objectMapper.readTree("""
                [{"card":{"targetPlayerId":"private"}}]
                """);
        assertThat(policy.publicPayloadFor("RoundParticipantReady", payload).isNull())
                .isTrue();
        assertThat(policy.publicPayloadFor("RoundActionModeSelected", payload).isNull())
                .isTrue();
    }

    @Test
    void roundReadinessContainsOnlyThePublicCoordinateAndActor() {
        var gameId = UUID.randomUUID();
        var playerId = UUID.randomUUID();
        var payload = objectMapper.readTree("""
                {"gameId":"%s","playerId":"%s","eraNumber":1,"roundNumber":2,
                 "card":{"targetPlayerId":"private"},"special":{"targetOutcomeId":"private"}}
                """.formatted(gameId, playerId));
        assertThat(policy.deliveryFor("RoundParticipantReady")).isEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("ActorRoundPlanLocked")).isEqualTo(NotificationPolicy.Delivery.NEVER);
        var publicPayload = policy.publicPayloadFor("RoundParticipantReady", payload);
        assertThat(publicPayload).isEqualTo(objectMapper.readTree("""
                {"gameId":"%s","playerId":"%s","eraNumber":1,"roundNumber":2}
                """.formatted(gameId, playerId)));
    }

    @Test
    void classifiesPublicTargetedPrivateAndUnknownEventsExplicitly() {
        assertThat(policy.deliveryFor("ParadoxCascaded")).isEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("BandedProbabilityPublished")).isEqualTo(NotificationPolicy.Delivery.NEVER);
        assertThat(policy.deliveryFor("AdjustedBandsPublished")).isEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("FactionAssigned")).isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("HandSelected")).isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("ProbabilityStateRevealed")).isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("PlayerJammed")).isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("SpecialActionAvailabilityReported"))
                .isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("InfluenceTraced")).isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("HandCardIntercepted")).isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("ForesightRevealed")).isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("ThreadRejected")).isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("SpecialRejected")).isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("ChainProtectionArmed")).isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("ChainProtectionConsumed")).isEqualTo(NotificationPolicy.Delivery.TARGETED);
        assertThat(policy.deliveryFor("ChainLinkThreaded")).isEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("ChainReAnchored")).isEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("ChainLinkInvalidated")).isEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("EraResolutionCompleted")).isEqualTo(NotificationPolicy.Delivery.NEVER);
        assertThat(policy.deliveryFor("ProbabilityStateCalculated")).isEqualTo(NotificationPolicy.Delivery.NEVER);
        assertThat(policy.deliveryFor("UnknownEvent")).isEqualTo(NotificationPolicy.Delivery.NEVER);
        assertThat(policy.deliveryFor("ChainLinkAdded")).isEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("ChainCompleted")).isEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("ChainBroken")).isEqualTo(NotificationPolicy.Delivery.BROADCAST);
    }

    @Test
    void revealFamilyIsNeverBroadcast() {
        assertThat(policy.deliveryFor("ProbabilityStateRevealed")).isNotEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("InfluenceTraced")).isNotEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("PlayerJammed")).isNotEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("HandCardIntercepted")).isNotEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("ForesightRevealed")).isNotEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("ThreadRejected")).isNotEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("SpecialRejected")).isNotEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("ChainProtectionArmed")).isNotEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.deliveryFor("ChainProtectionConsumed")).isNotEqualTo(NotificationPolicy.Delivery.BROADCAST);
    }

    @Test
    void chainEventsRedactTheirIdentityFieldsOnly() {
        assertThat(policy.identityFieldsToRedact("ChainLinkThreaded")).isEqualTo(Set.of("playerId"));
        assertThat(policy.identityFieldsToRedact("ChainLinkAdded")).isEqualTo(Set.of("playerId"));
        assertThat(policy.identityFieldsToRedact("ChainReAnchored")).isEqualTo(Set.of("playerId"));
        assertThat(policy.identityFieldsToRedact("ChainCompleted")).isEqualTo(Set.of("playerId"));
        assertThat(policy.identityFieldsToRedact("ChainBroken"))
                .isEqualTo(Set.of("playerId", "brokenByPlayerId", "targetPlayerId"));
    }

    @Test
    void nonChainEventsHaveNoRedaction() {
        assertThat(policy.identityFieldsToRedact("ParadoxCascaded")).isEmpty();
        assertThat(policy.identityFieldsToRedact("FactionRevealed")).isEmpty();
        assertThat(policy.identityFieldsToRedact("UnknownEvent")).isEmpty();
    }

    @Test
    void publicCascadePayloadOmitsCarryForwardWeightsWithoutMutatingTheSource() {
        var payload = objectMapper.readTree("""
                {"affectedEventId":"%s","carryForwardProbabilityState":[
                  {"outcomeId":"%s","probability":50}
                ]}
                """.formatted(UUID.randomUUID(), UUID.randomUUID()));

        var publicPayload = policy.publicPayloadFor("ParadoxCascaded", payload);

        assertThat(publicPayload.has("carryForwardProbabilityState")).isFalse();
        assertThat(payload.has("carryForwardProbabilityState")).isTrue();
    }

    @Test
    void publicEventDrawKeepsPrintedWeightsForFreshAndCarriedEvents() {
        var payload = objectMapper.readTree("""
                {"events":[
                  {"carryOverState":"CASCADED","outcomes":[{"initialProbability":60}]},
                  {"carryOverState":"FRESH","outcomes":[{"initialProbability":34}]}
                ]}
                """);

        var publicPayload = policy.publicPayloadFor("EventsDrawn", payload);

        assertThat(publicPayload
                        .get("events")
                        .get(0)
                        .get("outcomes")
                        .get(0)
                        .get("initialProbability")
                        .asInt())
                .isEqualTo(60);
        assertThat(publicPayload
                        .get("events")
                        .get(1)
                        .get("outcomes")
                        .get(0)
                        .get("initialProbability")
                        .asInt())
                .isEqualTo(34);
    }

    @Test
    void privateProbabilityRevealRetainsExactWeights() {
        var payload = objectMapper.readTree("""
                {"playerId":"%s","outcomes":[{"outcomeId":"%s","probability":50}]}
                """.formatted(UUID.randomUUID(), UUID.randomUUID()));

        var privatePayload = policy.publicPayloadFor("ProbabilityStateRevealed", payload);

        assertThat(privatePayload.get("outcomes").get(0).get("probability").asInt())
                .isEqualTo(50);
    }

    @Test
    void onlyPublicMarksCanBeBroadcast() {
        assertThat(policy.deliveryFor("ObjectiveMarksBanked")).isEqualTo(NotificationPolicy.Delivery.BROADCAST);
        for (var name : Set.of(
                "ScoresUpdated",
                "EraStandingsUpdated",
                "MimicCopyResolved",
                "AnnihilationResolved",
                "EraResolutionCompleted")) {
            assertThat(policy.deliveryFor(name)).isEqualTo(NotificationPolicy.Delivery.NEVER);
        }
        var player = UUID.randomUUID();
        var input = objectMapper.readTree("""
                {"eraNumber":2,"evaluations":[1],"marks":[
                    {"playerId":"%s","delta":1,"total":2,"reason":"PRIVATE","target":{}}
                ]}
                """.formatted(player));

        assertThat(policy.publicPayloadFor("ObjectiveMarksBanked", input))
                .isEqualTo(objectMapper.readTree("""
                {"eraNumber":2,"marks":[{"playerId":"%s","delta":1,"total":2}]}
                """.formatted(player)));
        assertThat(input.has("evaluations")).isTrue();
    }

    @Test
    void malformedOrRepeatedSeatsAreNeverDelivered() {
        var player = UUID.randomUUID();
        var valid = """
                {"playerId":"%s","delta":1,"total":2}
                """.formatted(player);
        for (var row : Set.of(valid, "null", "{}", "{\"playerId\":\"bad\",\"delta\":1,\"total\":2}")) {
            var input = objectMapper.readTree("{\"marks\":[" + valid + "," + row + "]}");
            assertThat(policy.publicPayloadFor("ObjectiveMarksBanked", input).isNull())
                    .isTrue();
        }
    }
}
