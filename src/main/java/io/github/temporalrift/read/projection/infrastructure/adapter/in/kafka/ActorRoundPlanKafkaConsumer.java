package io.github.temporalrift.read.projection.infrastructure.adapter.in.kafka;

import static io.github.temporalrift.asyncapi.actorroundplanevents.GeneratedChannelContract.ACTOR_ROUND_PLAN_LOCKED_EVENT_TYPE;
import static org.springframework.transaction.annotation.Propagation.REQUIRES_NEW;

import java.util.Set;
import java.util.UUID;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.asyncapi.actorroundplanevents.GeneratedChannelContract.ActorRoundPlanLockedPayload;
import io.github.temporalrift.asyncapi.actorroundplanevents.GeneratedChannelContract.RoundPlanCard;
import io.github.temporalrift.asyncapi.actorroundplanevents.GeneratedChannelContract.RoundPlanDeclaration;
import io.github.temporalrift.asyncapi.actorroundplanevents.GeneratedChannelContract.RoundPlanSpecial;
import io.github.temporalrift.read.projection.domain.model.DeclarationOffer;
import io.github.temporalrift.read.projection.domain.model.RoundPlan;
import io.github.temporalrift.read.shared.infrastructure.adapter.in.kafka.InboundEventAdmission;
import io.github.temporalrift.read.shared.infrastructure.adapter.in.kafka.MessageHeaders;

@Component
class ActorRoundPlanKafkaConsumer {
    private static final String CONSUMER = "projection.actor-round-plans";
    private static final Set<String> KNOWN = Set.of(ACTOR_ROUND_PLAN_LOCKED_EVENT_TYPE);
    private final InboundEventAdmission admission;
    private final ProjectionEventApplier applier;
    private final ObjectMapper objectMapper;
    private final KafkaSkipMetrics skipMetrics;

    ActorRoundPlanKafkaConsumer(
            InboundEventAdmission admission,
            ProjectionEventApplier applier,
            ObjectMapper objectMapper,
            KafkaSkipMetrics skipMetrics) {
        this.admission = admission;
        this.applier = applier;
        this.objectMapper = objectMapper;
        this.skipMetrics = skipMetrics;
    }

    @KafkaListener(topics = "game.actor-round-plans", groupId = "read-service." + CONSUMER)
    @Transactional(propagation = REQUIRES_NEW)
    public void handle(Message<Object> message) {
        UnsupportedEventGate.accept(
                        message, CONSUMER, KNOWN, UnsupportedEventGate.CURRENT_ENVELOPE_VERSION, skipMetrics, admission)
                .filter(eventId ->
                        ACTOR_ROUND_PLAN_LOCKED_EVENT_TYPE.equals(MessageHeaders.asString(message, "eventType")))
                .ifPresent(eventId -> {
                    var payload = GameEventPayloads.read(
                            objectMapper, message.getPayload(), ActorRoundPlanLockedPayload.class);
                    var gameHeader = MessageHeaders.asString(message, "gameId");
                    if (gameHeader == null || !payload.gameId().equals(UUID.fromString(gameHeader))) {
                        throw new IllegalArgumentException("Round plan game does not match the event envelope");
                    }
                    var plan = payload.plan();
                    applier.applyActorRoundPlan(new RoundPlan(
                            payload.gameId(),
                            plan.playerId(),
                            payload.eraNumber(),
                            payload.roundNumber(),
                            plan.planId(),
                            card(plan.card()),
                            special(plan.special()),
                            declaration(plan.declaration())));
                });
    }

    private static RoundPlan.Card card(RoundPlanCard card) {
        if (card == null) {
            return null;
        }
        return new RoundPlan.Card(
                card.cardInstanceId(),
                card.targetEventId(),
                card.sourceOutcomeId(),
                card.targetOutcomeId(),
                card.targetPlayerId(),
                card.targetEventIds(),
                card.nullifyTargets() == null
                        ? null
                        : card.nullifyTargets().stream()
                                .map(target -> new RoundPlan.SlotTarget(
                                        target.playerId(),
                                        RoundPlan.Slot.valueOf(target.slot().name())))
                                .toList(),
                card.disguiseCategory() == null
                        ? null
                        : RoundPlan.CardCategory.valueOf(card.disguiseCategory().name()));
    }

    private static RoundPlan.Special special(RoundPlanSpecial special) {
        return special == null
                ? null
                : new RoundPlan.Special(
                        RoundPlan.SpecialAction.valueOf(special.specialAction().name()),
                        special.targetEventId(),
                        special.targetOutcomeId(),
                        special.targetPlayerId(),
                        special.foresightMode() == null
                                ? null
                                : special.foresightMode().name(),
                        special.reservation() == null
                                ? null
                                : new RoundPlan.Reservation(
                                        special.reservation().catalogEventId(),
                                        special.reservation().outcomeIndex()));
    }

    private static RoundPlan.Declaration declaration(RoundPlanDeclaration declaration) {
        return declaration == null
                ? null
                : new RoundPlan.Declaration(
                        DeclarationOffer.Mode.valueOf(declaration.mode().name()),
                        declaration.targetEventId(),
                        declaration.targetOutcomeId());
    }
}
