package io.github.temporalrift.read.projection.infrastructure.adapter.in.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.verifyNoInteractions;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.AdjustedBandsPublishedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.AnnihilationResolvedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainBrokenPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainCompletedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkAddedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkInvalidatedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkThreadedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainReAnchoredPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxCascadedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxDetectedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ProbabilityStateRevealedPayload;
import io.github.temporalrift.read.shared.ProcessedEventPort;
import io.github.temporalrift.read.shared.infrastructure.adapter.in.kafka.InboundEventAdmission;

@ExtendWith(MockitoExtension.class)
class TimelineEventsKafkaConsumerTest {

    @Mock
    ProcessedEventPort processedEvents;

    @Mock
    ProjectionEventApplier applier;

    @Mock
    ObjectMapper objectMapper;

    @Mock
    KafkaSkipMetrics skipMetrics;

    @Test
    void handle_newEvent_claimsForTimelineEventsConsumer() {
        var eventId = UUID.randomUUID();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics)
                .handle(KafkaTestMessages.withEventId(eventId));

        then(processedEvents).should().claim(eventId, "projection.timeline-events");
    }

    @Test
    void handle_noEventTypeHeader_doesNotDispatch() {
        var eventId = UUID.randomUUID();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics)
                .handle(KafkaTestMessages.withEventId(eventId));

        verifyNoInteractions(applier);
    }

    @Test
    void handle_adjustedBandsPublished_dispatchesTheGeneratedPayload() {
        var eventId = UUID.randomUUID();
        var payload = new AdjustedBandsPublishedPayload(UUID.randomUUID(), 1, List.of());
        var message = MessageBuilder.withPayload((Object) payload)
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "AdjustedBandsPublished")
                .setHeader("occurredAt", "2026-09-16T00:00:00Z")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);
        given(objectMapper.convertValue(payload, AdjustedBandsPublishedPayload.class))
                .willReturn(payload);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics).handle(message);

        then(applier).should().applyAdjustedBandsPublished(payload);
    }

    @Test
    void handle_paradoxDetected_isAppliedWithItsParadoxes() {
        var eventId = UUID.randomUUID();
        var gameId = UUID.randomUUID();
        var paradoxId = UUID.randomUUID();
        var affectedEventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        var body = """
                {"gameId":"%s","eraNumber":1,"paradoxes":[{"paradoxId":"%s","type":"DEAD_HEAT",\
                "affectedEventId":"%s","affectedOutcomeIds":["%s"],"description":"Dead heat"}]}
                """.formatted(gameId, paradoxId, affectedEventId, outcomeId);
        var message = MessageBuilder.withPayload((Object) body.getBytes(StandardCharsets.UTF_8))
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "ParadoxDetected")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);

        new TimelineEventsKafkaConsumer(admission(), applier, new ObjectMapper(), skipMetrics).handle(message);

        var captor = ArgumentCaptor.forClass(ParadoxDetectedPayload.class);
        then(applier).should().applyParadoxDetected(captor.capture());
        assertThat(captor.getValue().paradoxes()).singleElement().satisfies(paradox -> {
            assertThat(paradox.paradoxId()).isEqualTo(paradoxId);
            assertThat(paradox.affectedOutcomeIds()).containsExactly(outcomeId);
        });
    }

    @Test
    void handle_paradoxCascade_deserializesAllFindings() {
        var eventId = UUID.randomUUID();
        var gameId = UUID.randomUUID();
        var paradoxId = UUID.randomUUID();
        var secondId = UUID.randomUUID();
        var affectedEventId = UUID.randomUUID();
        var body = """
                {"gameId":"%s","eraNumber":1,"paradoxId":"%s","paradoxIds":["%s","%s"],
                 "affectedEventId":"%s","carryForwardProbabilityState":[]}
                """.formatted(gameId, paradoxId, paradoxId, secondId, affectedEventId);
        var message = MessageBuilder.withPayload((Object) body.getBytes(StandardCharsets.UTF_8))
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "ParadoxCascaded")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);

        new TimelineEventsKafkaConsumer(admission(), applier, new ObjectMapper(), skipMetrics).handle(message);

        var captor = ArgumentCaptor.forClass(ParadoxCascadedPayload.class);
        then(applier).should().applyParadoxCascaded(captor.capture());
        assertThat(captor.getValue().paradoxIds()).containsExactly(paradoxId, secondId);
    }

    @Test
    void handle_redeliveredAdjustedBandsPublished_isSkippedWithoutReclaiming() {
        var eventId = UUID.randomUUID();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(false);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics)
                .handle(KafkaTestMessages.withEventIdAndEventType(eventId, "AdjustedBandsPublished"));

        verifyNoInteractions(applier);
    }

    @Test
    void handle_unrecognizedEventType_doesNotClaimOrThrow() {
        var eventId = UUID.randomUUID();

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics)
                .handle(KafkaTestMessages.withEventIdAndEventType(eventId, "SomeFutureEventType"));

        verifyNoInteractions(processedEvents, applier);
        then(skipMetrics).should().recordUnknownType();
    }

    @Test
    void handle_unsupportedVersion_doesNotClaimOrDispatch() {
        var eventId = UUID.randomUUID();
        var message = MessageBuilder.withPayload((Object) new byte[0])
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "OutcomeApplied")
                .setHeader("version", "2")
                .build();

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics).handle(message);

        verifyNoInteractions(processedEvents, applier);
        then(skipMetrics).should().recordUnsupportedVersion("projection.timeline-events");
    }

    @Test
    void handle_probabilityStateRevealed_dispatchesTheGeneratedPayload() {
        var eventId = UUID.randomUUID();
        var payload = new ProbabilityStateRevealedPayload(
                UUID.randomUUID(), 2, 1, UUID.randomUUID(), UUID.randomUUID(), List.of());
        var message = MessageBuilder.withPayload((Object) payload)
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "ProbabilityStateRevealed")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);
        given(objectMapper.convertValue(payload, ProbabilityStateRevealedPayload.class))
                .willReturn(payload);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics).handle(message);

        then(applier).should().applyProbabilityStateRevealed(payload);
    }

    @Test
    void handle_chainLinkThreaded_dispatchesTheGeneratedPayload() {
        var eventId = UUID.randomUUID();
        var payload = new ChainLinkThreadedPayload(
                null, UUID.randomUUID(), 2, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        var message = MessageBuilder.withPayload((Object) payload)
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "ChainLinkThreaded")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);
        given(objectMapper.convertValue(payload, ChainLinkThreadedPayload.class))
                .willReturn(payload);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics).handle(message);

        then(applier).should().applyChainLinkThreaded(payload);
    }

    @Test
    void handle_chainLinkInvalidated_dispatchesTheGeneratedPayload() {
        var eventId = UUID.randomUUID();
        var payload = new ChainLinkInvalidatedPayload(
                null,
                UUID.randomUUID(),
                2,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                2,
                null);
        var message = MessageBuilder.withPayload((Object) payload)
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "ChainLinkInvalidated")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);
        given(objectMapper.convertValue(payload, ChainLinkInvalidatedPayload.class))
                .willReturn(payload);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics).handle(message);

        then(applier).should().applyChainLinkInvalidated(payload);
    }

    @Test
    void handle_annihilationResolved_dispatchesTheGeneratedPayload() {
        var eventId = UUID.randomUUID();
        var payload = new AnnihilationResolvedPayload(
                UUID.randomUUID(),
                2,
                1,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                false,
                null,
                false,
                true);
        var message = MessageBuilder.withPayload((Object) payload)
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "AnnihilationResolved")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);
        given(objectMapper.convertValue(payload, AnnihilationResolvedPayload.class))
                .willReturn(payload);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics).handle(message);

        then(applier).should().applyAnnihilationResolved(payload);
    }

    @Test
    void handle_mimicCopyResolved_isClaimedButNeverProjected() {
        var eventId = UUID.randomUUID();
        var message = MessageBuilder.withPayload((Object) "{}")
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "MimicCopyResolved")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics).handle(message);

        then(processedEvents).should().claim(eventId, "projection.timeline-events");
        verifyNoInteractions(applier);
    }

    @Test
    void handle_chainLinkAdded_dispatchesTheGeneratedPayload() {
        var eventId = UUID.randomUUID();
        var payload = new ChainLinkAddedPayload(
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                1,
                null,
                1);
        var message = MessageBuilder.withPayload((Object) payload)
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "ChainLinkAdded")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);
        given(objectMapper.convertValue(payload, ChainLinkAddedPayload.class)).willReturn(payload);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics).handle(message);

        then(applier).should().applyChainLinkAdded(payload);
    }

    @Test
    void handle_chainCompleted_dispatchesTheGeneratedPayload() {
        var eventId = UUID.randomUUID();
        var payload =
                new ChainCompletedPayload(null, UUID.randomUUID(), 1, UUID.randomUUID(), UUID.randomUUID(), List.of());
        var message = MessageBuilder.withPayload((Object) payload)
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "ChainCompleted")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);
        given(objectMapper.convertValue(payload, ChainCompletedPayload.class)).willReturn(payload);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics).handle(message);

        then(applier).should().applyChainCompleted(payload);
    }

    @Test
    void handle_chainBroken_dispatchesTheGeneratedPayload() {
        var eventId = UUID.randomUUID();
        var payload = new ChainBrokenPayload(
                null, UUID.randomUUID(), 1, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 2);
        var message = MessageBuilder.withPayload((Object) payload)
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "ChainBroken")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);
        given(objectMapper.convertValue(payload, ChainBrokenPayload.class)).willReturn(payload);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics).handle(message);

        then(applier).should().applyChainBroken(payload);
    }

    @Test
    void handle_chainReAnchored_dispatchesTheGeneratedPayload() {
        var eventId = UUID.randomUUID();
        var payload = new ChainReAnchoredPayload(
                null,
                UUID.randomUUID(),
                1,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                2);
        var message = MessageBuilder.withPayload((Object) payload)
                .setHeader("eventId", eventId.toString())
                .setHeader("eventType", "ChainReAnchored")
                .setHeader("version", "1")
                .build();
        given(processedEvents.claim(eventId, "projection.timeline-events")).willReturn(true);
        given(objectMapper.convertValue(payload, ChainReAnchoredPayload.class)).willReturn(payload);

        new TimelineEventsKafkaConsumer(admission(), applier, objectMapper, skipMetrics).handle(message);

        then(applier).should().applyChainReAnchored(payload);
    }

    private InboundEventAdmission admission() {
        return new InboundEventAdmission(inbound -> true, processedEvents);
    }
}
