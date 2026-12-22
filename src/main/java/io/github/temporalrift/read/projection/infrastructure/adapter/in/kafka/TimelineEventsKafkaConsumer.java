package io.github.temporalrift.read.projection.infrastructure.adapter.in.kafka;

import static org.springframework.transaction.annotation.Propagation.REQUIRES_NEW;

import java.time.Instant;
import java.util.Set;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.AdjustedBandsPublishedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.AnnihilationResolvedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainBrokenPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainCompletedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkAddedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkInvalidatedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkThreadedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainReAnchoredPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.EraOpeningPublishedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.EraResolutionCompletedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ForesightReservationChangedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ForesightWritingStateChangedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.OutcomeAppliedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxCascadedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxDetectedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxResolutionPhaseStartedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxResolvedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ProbabilityStateRevealedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.WeaverConnectionStatePublishedPayload;
import io.github.temporalrift.read.shared.infrastructure.adapter.in.kafka.InboundEventAdmission;
import io.github.temporalrift.read.shared.infrastructure.adapter.in.kafka.MessageHeaders;

/** Consumes {@code timeline.events} (resolution facts from timeline-service). */
@Component
class TimelineEventsKafkaConsumer {

    private static final String EVENT_TYPE_HEADER = "eventType";
    private static final String CONSUMER = "projection.timeline-events";

    // Must be every type on timeline.events, not just the ones this consumer applies — narrowing this
    // would misclassify a legitimate, still-unapplied type as unsupported and skip it without claiming.
    private static final Set<String> KNOWN_EVENT_TYPES = Set.of(
            GeneratedChannelContract.ERA_OPENING_PUBLISHED_EVENT_TYPE,
            GeneratedChannelContract.FORESIGHT_RESERVATION_CHANGED_EVENT_TYPE,
            GeneratedChannelContract.FORESIGHT_WRITING_STATE_CHANGED_EVENT_TYPE,
            GeneratedChannelContract.WEAVER_CONNECTION_STATE_PUBLISHED_EVENT_TYPE,
            GeneratedChannelContract.RESOLUTION_STARTED_EVENT_TYPE,
            GeneratedChannelContract.PROBABILITY_STATE_CALCULATED_EVENT_TYPE,
            GeneratedChannelContract.PROBABILITY_STATE_REVEALED_EVENT_TYPE,
            GeneratedChannelContract.ADJUSTED_BANDS_PUBLISHED_EVENT_TYPE,
            GeneratedChannelContract.PARADOX_DETECTED_EVENT_TYPE,
            GeneratedChannelContract.PARADOX_RESOLUTION_PHASE_STARTED_EVENT_TYPE,
            GeneratedChannelContract.PARADOX_RESOLVED_EVENT_TYPE,
            GeneratedChannelContract.PARADOX_CASCADED_EVENT_TYPE,
            GeneratedChannelContract.OUTCOME_APPLIED_EVENT_TYPE,
            GeneratedChannelContract.ERA_RESOLUTION_COMPLETED_EVENT_TYPE,
            GeneratedChannelContract.CHAIN_LINK_THREADED_EVENT_TYPE,
            GeneratedChannelContract.CHAIN_LINK_ADDED_EVENT_TYPE,
            GeneratedChannelContract.CHAIN_COMPLETED_EVENT_TYPE,
            GeneratedChannelContract.CHAIN_BROKEN_EVENT_TYPE,
            GeneratedChannelContract.CHAIN_LINK_INVALIDATED_EVENT_TYPE,
            GeneratedChannelContract.THREAD_REJECTED_EVENT_TYPE,
            GeneratedChannelContract.CORRUPT_INVERSION_CONFIRMED_EVENT_TYPE,
            GeneratedChannelContract.RESOLUTION_FAILED_EVENT_TYPE,
            // Private/tactical, no projection effect — same treatment as THREAD_REJECTED above.
            GeneratedChannelContract.SPECIAL_REJECTED_EVENT_TYPE,
            GeneratedChannelContract.CHAIN_PROTECTION_ARMED_EVENT_TYPE,
            GeneratedChannelContract.CHAIN_PROTECTION_CONSUMED_EVENT_TYPE,
            GeneratedChannelContract.CASCADE_CARRIED_FORWARD_EVENT_TYPE,
            GeneratedChannelContract.CHAIN_RE_ANCHORED_EVENT_TYPE,
            GeneratedChannelContract.ANNIHILATION_RESOLVED_EVENT_TYPE,
            // Service-to-service only: claimed so it is acknowledged, never projected for players.
            GeneratedChannelContract.MIMIC_COPY_RESOLVED_EVENT_TYPE);

    private final InboundEventAdmission admission;
    private final ProjectionEventApplier applier;
    private final ObjectMapper objectMapper;
    private final KafkaSkipMetrics skipMetrics;

    TimelineEventsKafkaConsumer(
            InboundEventAdmission admission,
            ProjectionEventApplier applier,
            ObjectMapper objectMapper,
            KafkaSkipMetrics skipMetrics) {
        this.admission = admission;
        this.applier = applier;
        this.objectMapper = objectMapper;
        this.skipMetrics = skipMetrics;
    }

    @KafkaListener(topics = "timeline.events", groupId = "read-service." + CONSUMER)
    @Transactional(propagation = REQUIRES_NEW)
    public void handle(Message<Object> message) {
        UnsupportedEventGate.accept(
                        message,
                        CONSUMER,
                        KNOWN_EVENT_TYPES,
                        UnsupportedEventGate.CURRENT_ENVELOPE_VERSION,
                        skipMetrics,
                        admission)
                .ifPresent(eventId -> dispatch(message));
    }

    private void dispatch(Message<Object> message) {
        var eventType = MessageHeaders.asString(message, EVENT_TYPE_HEADER);
        switch (eventType) {
            case "EraOpeningPublished" ->
                applier.applyEraOpeningPublished(read(message, EraOpeningPublishedPayload.class));
            case "ForesightReservationChanged" ->
                applier.applyForesightReservationChanged(read(message, ForesightReservationChangedPayload.class));
            case "ForesightWritingStateChanged" ->
                applier.applyForesightWritingStateChanged(read(message, ForesightWritingStateChangedPayload.class));
            case "WeaverConnectionStatePublished" ->
                applier.applyWeaverConnectionStatePublished(
                        read(message, WeaverConnectionStatePublishedPayload.class),
                        message.getHeaders().get(KafkaHeaders.OFFSET, Long.class));
            case "EraResolutionCompleted" ->
                applier.applyEraResolutionCompleted(read(message, EraResolutionCompletedPayload.class));
            case null -> {
                // No eventType header — nothing to dispatch.
            }
            case "OutcomeApplied" -> applier.applyOutcomeApplied(read(message, OutcomeAppliedPayload.class));
            case "ParadoxDetected" -> applier.applyParadoxDetected(read(message, ParadoxDetectedPayload.class));
            case "ParadoxResolutionPhaseStarted" ->
                applier.applyParadoxResolutionPhaseStarted(
                        read(message, ParadoxResolutionPhaseStartedPayload.class), occurredAt(message));
            case "ParadoxResolved" -> applier.applyParadoxResolved(read(message, ParadoxResolvedPayload.class));
            case "ParadoxCascaded" -> applier.applyParadoxCascaded(read(message, ParadoxCascadedPayload.class));
            case "ProbabilityStateRevealed" ->
                applier.applyProbabilityStateRevealed(read(message, ProbabilityStateRevealedPayload.class));
            case "AdjustedBandsPublished" ->
                applier.applyAdjustedBandsPublished(read(message, AdjustedBandsPublishedPayload.class));
            case "ChainLinkAdded" -> applier.applyChainLinkAdded(read(message, ChainLinkAddedPayload.class));
            case "ChainLinkThreaded" -> applier.applyChainLinkThreaded(read(message, ChainLinkThreadedPayload.class));
            case "ChainLinkInvalidated" ->
                applier.applyChainLinkInvalidated(read(message, ChainLinkInvalidatedPayload.class));
            case "ChainCompleted" -> applier.applyChainCompleted(read(message, ChainCompletedPayload.class));
            case "ChainBroken" -> applier.applyChainBroken(read(message, ChainBrokenPayload.class));
            case "ChainReAnchored" -> applier.applyChainReAnchored(read(message, ChainReAnchoredPayload.class));
            case "AnnihilationResolved" ->
                applier.applyAnnihilationResolved(read(message, AnnihilationResolvedPayload.class));
            default -> {
                // Other timeline.events types aren't consumed by this projection.
            }
        }
    }

    private <T> T read(Message<Object> message, Class<T> type) {
        return GameEventPayloads.read(objectMapper, message.getPayload(), type);
    }

    private static Instant occurredAt(Message<Object> message) {
        var value = MessageHeaders.asString(message, "occurredAt");
        return value == null ? null : Instant.parse(value);
    }
}
