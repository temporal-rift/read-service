package io.github.temporalrift.read.projection.infrastructure.adapter.in.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.read.projection.domain.model.DeclarationOffer;
import io.github.temporalrift.read.projection.domain.model.RoundPlan;
import io.github.temporalrift.read.shared.infrastructure.adapter.in.kafka.InboundEventAdmission;

@ExtendWith(MockitoExtension.class)
class ActorRoundPlanKafkaConsumerTest {
    private static final String CONSUMER = "projection.actor-round-plans";
    private final UUID gameId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();
    private final UUID planId = UUID.randomUUID();
    private final UUID opponent = UUID.randomUUID();
    private final UUID targetEvent = UUID.randomUUID();
    private final UUID targetOutcome = UUID.randomUUID();
    private final ObjectMapper mapper = new ObjectMapper();

    @Mock
    InboundEventAdmission admission;

    @Mock
    ProjectionEventApplier applier;

    @Mock
    KafkaSkipMetrics skipMetrics;

    @Test
    void reservedPlanRetainsThePrivateCatalogCoordinate() {
        var special = Map.of(
                "specialAction",
                "FORESIGHT",
                "foresightMode",
                "RESERVE",
                "reservation",
                Map.of("catalogEventId", targetEvent, "outcomeIndex", 1));
        var plan = Map.of("playerId", playerId, "planId", planId, "special", special);
        var receipt = MessageBuilder.withPayload((Object) mapper.writeValueAsBytes(
                        Map.of("gameId", gameId, "eraNumber", 1, "roundNumber", 2, "plan", plan)))
                .copyHeaders(message(gameId, "CARD").getHeaders())
                .build();
        given(admission.admit(receipt, CONSUMER)).willReturn(Optional.of(UUID.randomUUID()));
        consumer().handle(receipt);
        var captured = ArgumentCaptor.forClass(RoundPlan.class);
        then(applier).should().applyActorRoundPlan(captured.capture());
        var locked = captured.getValue().special();
        assertThat(locked.foresightMode()).isEqualTo("RESERVE");
        assertThat(locked.reservation()).isEqualTo(new RoundPlan.Reservation(targetEvent, 1));
    }

    @Test
    void receiptRecoversSlotTargetsAndFixedDeclaration() {
        var message = message(gameId, "SPECIAL");
        given(admission.admit(message, CONSUMER)).willReturn(Optional.of(UUID.randomUUID()));
        consumer().handle(message);
        var captured = ArgumentCaptor.forClass(RoundPlan.class);
        then(applier).should().applyActorRoundPlan(captured.capture());
        var plan = captured.getValue();
        assertThat(plan.gameId()).isEqualTo(gameId);
        assertThat(plan.playerId()).isEqualTo(playerId);
        assertThat(plan.planId()).isEqualTo(planId);
        assertThat(plan.card().nullifyTargets())
                .containsExactly(new RoundPlan.SlotTarget(opponent, RoundPlan.Slot.SPECIAL));
        assertThat(plan.declaration())
                .isEqualTo(new RoundPlan.Declaration(DeclarationOffer.Mode.RALLY, targetEvent, targetOutcome));
    }

    @Test
    void receiptForDifferentEnvelopeGameCannotChangeProjection() {
        var message = message(UUID.randomUUID(), "CARD");
        given(admission.admit(message, CONSUMER)).willReturn(Optional.of(UUID.randomUUID()));
        assertThatIllegalArgumentException().isThrownBy(() -> consumer().handle(message));
        verifyNoInteractions(applier);
    }

    @Test
    void unsupportedChoiceCannotCorruptParticipantProjection() {
        var message = message(gameId, "UNKNOWN_FUTURE_SLOT");
        given(admission.admit(message, CONSUMER)).willReturn(Optional.of(UUID.randomUUID()));
        assertThatIllegalArgumentException().isThrownBy(() -> consumer().handle(message));
        verifyNoInteractions(applier);
    }

    private ActorRoundPlanKafkaConsumer consumer() {
        return new ActorRoundPlanKafkaConsumer(admission, applier, mapper, skipMetrics);
    }

    private Message<Object> message(UUID envelopeGameId, String slot) {
        var card = Map.of(
                "cardInstanceId",
                UUID.randomUUID(),
                "cardType",
                "NULLIFY",
                "grade",
                "I",
                "nullifyTargets",
                List.of(Map.of("playerId", opponent, "slot", slot)));
        var declaration = Map.of("mode", "RALLY", "targetEventId", targetEvent, "targetOutcomeId", targetOutcome);
        var plan = Map.of("playerId", playerId, "planId", planId, "card", card, "declaration", declaration);
        return MessageBuilder.withPayload((Object) mapper.writeValueAsBytes(
                        Map.of("gameId", gameId, "eraNumber", 1, "roundNumber", 1, "plan", plan)))
                .setHeader("eventType", "ActorRoundPlanLocked")
                .setHeader("version", "1")
                .setHeader("eventId", UUID.randomUUID().toString())
                .setHeader("gameId", envelopeGameId.toString())
                .build();
    }
}
