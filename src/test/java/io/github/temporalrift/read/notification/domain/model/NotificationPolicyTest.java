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
    void scoresUpdatedKeepsFactionAndReasonOnlyForTheOwningEntry() {
        var owner = UUID.randomUUID();
        var opponent = UUID.randomUUID();
        var payload = objectMapper.readTree("""
                {"gameId":"%s","eraNumber":1,"updates":[
                    {"playerId":"%s","faction":"PROPHETS","pointsDelta":4,
                     "reason":"EVENT_RESOLVED_AS_WRITTEN","newTotal":12},
                    {"playerId":"%s","faction":"ERASERS","pointsDelta":2,
                     "reason":"ANNIHILATED_OUTCOME","newTotal":6}
                ]}
                """.formatted(UUID.randomUUID(), owner, opponent));

        var view = policy.scoresUpdatedFor(payload, owner);

        var updates = view.get("updates");
        var ownEntry = updates.get(0);
        assertThat(ownEntry.get("faction").asText()).isEqualTo("PROPHETS");
        assertThat(ownEntry.get("reason").asText()).isEqualTo("EVENT_RESOLVED_AS_WRITTEN");
        assertThat(ownEntry.get("playerId").asText()).isEqualTo(owner.toString());
        assertThat(ownEntry.get("pointsDelta").asInt()).isEqualTo(4);
        assertThat(ownEntry.get("newTotal").asInt()).isEqualTo(12);

        var opponentEntry = updates.get(1);
        assertThat(opponentEntry.has("faction")).isFalse();
        assertThat(opponentEntry.has("reason")).isFalse();
        assertThat(opponentEntry.get("playerId").asText()).isEqualTo(opponent.toString());
        assertThat(opponentEntry.get("pointsDelta").asInt()).isEqualTo(2);
        assertThat(opponentEntry.get("newTotal").asInt()).isEqualTo(6);
    }

    @Test
    void scoresUpdatedStripsEveryEntryWhenViewerOwnsNone() {
        var payload = objectMapper.readTree("""
                {"gameId":"%s","eraNumber":0,"updates":[
                    {"playerId":"%s","faction":"REVISIONISTS","pointsDelta":6,
                     "reason":"MIMIC_NEVER_TRACED","newTotal":18}
                ]}
                """.formatted(UUID.randomUUID(), UUID.randomUUID()));

        var view = policy.scoresUpdatedFor(payload, UUID.randomUUID());

        var entry = view.get("updates").get(0);
        assertThat(entry.has("faction")).isFalse();
        assertThat(entry.has("reason")).isFalse();
    }

    @Test
    void scoresUpdatedKeepsSuppressedByOnlyForItsOwner() {
        var owner = UUID.randomUUID();
        var payload = objectMapper.readTree("""
                {"gameId":"%s","eraNumber":1,"updates":[
                    {"playerId":"%s","faction":"ERASERS","pointsDelta":0,"reason":"CORRUPTED_OPPONENT_CARD",
                     "suppressedBy":"ANNIHILATED_OUTCOME","newTotal":9}
                ]}
                """.formatted(UUID.randomUUID(), owner));

        var ownView = policy.scoresUpdatedFor(payload, owner).get("updates").get(0);
        var otherView = policy.scoresUpdatedFor(payload, UUID.randomUUID())
                .get("updates")
                .get(0);

        assertThat(ownView.get("suppressedBy").asText()).isEqualTo("ANNIHILATED_OUTCOME");
        assertThat(ownView.get("reason").asText()).isEqualTo("CORRUPTED_OPPONENT_CARD");
        assertThat(otherView.has("suppressedBy")).isFalse();
        assertThat(otherView.has("reason")).isFalse();
        assertThat(otherView.has("faction")).isFalse();
        assertThat(otherView.get("pointsDelta").asInt()).isZero();
    }

    @Test
    void scoresUpdatedForwardsAVoidedBetReasonToItsOwnerUnchanged() {
        var owner = UUID.randomUUID();
        var payload = objectMapper.readTree("""
                {"gameId":"%s","eraNumber":2,"updates":[
                    {"playerId":"%s","faction":"WEAVERS","pointsDelta":2,"reason":"CHAIN_LINK_VOIDED","newTotal":11}
                ]}
                """.formatted(UUID.randomUUID(), owner));

        var entry = policy.scoresUpdatedFor(payload, owner).get("updates").get(0);

        assertThat(entry.get("reason").asText()).isEqualTo("CHAIN_LINK_VOIDED");
    }

    @Test
    void eraStandingsAreBroadcastAndServiceOnlyResolutionFactsAreNeverForwarded() {
        assertThat(policy.deliveryFor("EraStandingsUpdated")).isEqualTo(NotificationPolicy.Delivery.BROADCAST);
        assertThat(policy.identityFieldsToRedact("EraStandingsUpdated")).isEmpty();
        assertThat(policy.deliveryFor("MimicCopyResolved")).isEqualTo(NotificationPolicy.Delivery.NEVER);
        assertThat(policy.deliveryFor("AnnihilationResolved")).isEqualTo(NotificationPolicy.Delivery.NEVER);
    }

    @Test
    void scoresUpdatedPassesThroughPayloadsWithoutAnUpdatesArray() {
        var payload = objectMapper.readTree("{\"gameId\":\"" + UUID.randomUUID() + "\"}");

        assertThat(policy.scoresUpdatedFor(payload, UUID.randomUUID())).isEqualTo(payload);
    }

    @Test
    void scoresUpdatedPublicViewRedactsAndOwnerViewDoesNotAliasInput() {
        var owner = UUID.fromString("12345678-1234-1234-1234-123456789abc");
        var payload = objectMapper.readTree("""
                {"updates":[{"playerId":"12345678-1234-1234-1234-123456789ABC",
                             "faction":"WEAVERS","reason":"PRIVATE","suppressedBy":"OTHER_PRIVATE"}]}
                """);

        var publicEntry =
                policy.publicPayloadFor("ScoresUpdated", payload).get("updates").get(0);
        var ownerEntry = policy.scoresUpdatedFor(payload, owner).get("updates").get(0);
        assertThat(publicEntry.has("faction")).isFalse();
        assertThat(publicEntry.has("reason")).isFalse();
        assertThat(publicEntry.has("suppressedBy")).isFalse();
        assertThat(ownerEntry)
                .isEqualTo(payload.get("updates").get(0))
                .isNotSameAs(payload.get("updates").get(0));
    }

    @Test
    void eraStandingsBroadcastIncludesOnlyPublicContractFields() {
        var payload = objectMapper.readTree("""
                {"gameId":"game","eraNumber":1,"privateField":true,"standings":[
                    {"playerId":"seat","eraScore":8,"eligible":true,"faction":"WEAVERS",
                     "eraAward":{"numerator":1,"denominator":2,"reason":"PRIVATE"},
                     "matchPoints":{"numerator":7,"denominator":2}}
                ]}
                """);
        var expected = objectMapper.readTree("""
                {"gameId":"game","eraNumber":1,"standings":[
                    {"playerId":"seat","eraScore":8,"eligible":true,
                     "eraAward":{"numerator":1,"denominator":2},
                     "matchPoints":{"numerator":7,"denominator":2}}
                ]}
                """);

        assertThat(policy.publicPayloadFor("EraStandingsUpdated", payload)).isEqualTo(expected);
        assertThat(payload.get("standings").get(0).has("faction")).isTrue();
    }
}
