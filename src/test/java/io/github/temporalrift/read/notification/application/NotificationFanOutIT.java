package io.github.temporalrift.read.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

import io.github.temporalrift.read.ReadServiceIntegrationTest;
import io.github.temporalrift.read.notification.application.port.in.FanOutNotificationUseCase;
import io.github.temporalrift.read.notification.domain.model.NotificationMessage;
import io.github.temporalrift.read.notification.domain.model.NotificationRecipient;
import io.github.temporalrift.read.notification.domain.model.NotificationSession;
import io.github.temporalrift.read.notification.domain.model.NotificationSessionRegistry;
import io.github.temporalrift.read.notification.domain.port.out.NotificationDeliveryPort;

@ReadServiceIntegrationTest
class NotificationFanOutIT {

    @Autowired
    FanOutNotificationUseCase fanOut;

    @Autowired
    NotificationSessionRegistry sessions;

    @Test
    void deliversPublicAndTargetedEventsToThreeSessionsWithoutForwardingTheResolutionBarrier() {
        var gameId = UUID.randomUUID();
        var targetPlayerId = UUID.randomUUID();
        var target = register(gameId, targetPlayerId);
        var second = register(gameId, UUID.randomUUID());
        var third = register(gameId, UUID.randomUUID());

        fanOut.fanOut(message(gameId, "ParadoxCascaded", "{}"));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            assertThat(target.messages()).hasSize(1);
            assertThat(second.messages()).hasSize(1);
            assertThat(third.messages()).hasSize(1);
        });

        fanOut.fanOut(message(gameId, "HandDealt", "{\"playerId\":\"" + targetPlayerId + "\"}"));

        assertThat(target.messages()).hasSize(2);
        assertThat(second.messages()).hasSize(1);
        assertThat(third.messages()).hasSize(1);

        fanOut.fanOut(message(gameId, "EraResolutionCompleted", "{}"));

        assertThat(target.messages()).hasSize(2);
        assertThat(second.messages()).hasSize(1);
        assertThat(third.messages()).hasSize(1);
    }

    @Test
    void chainBrokenIsDeliveredToEveryConnectedSessionWithoutIdentityFields() {
        var gameId = UUID.randomUUID();
        var playerId = UUID.randomUUID();
        var paradoxId = UUID.randomUUID();
        var sessionOne = register(gameId, UUID.randomUUID());
        var sessionTwo = register(gameId, UUID.randomUUID());

        fanOut.fanOut(message(
                gameId,
                "ChainBroken",
                "{\"gameId\":\"" + gameId + "\",\"playerId\":\"" + playerId + "\",\"paradoxId\":\"" + paradoxId
                        + "\",\"chainLengthAtBreak\":2}"));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            assertThat(sessionOne.messages()).hasSize(1);
            assertThat(sessionTwo.messages()).hasSize(1);
        });
        for (var session : List.of(sessionOne, sessionTwo)) {
            var payload = session.messages().getFirst().payload();
            assertThat(payload.has("playerId")).isFalse();
            assertThat(payload.get("chainLengthAtBreak").asInt()).isEqualTo(2);
        }
    }

    @Test
    void onlyThePublicBankReachesPlayersAndObservers() {
        var gameId = UUID.randomUUID();
        var playerA = UUID.randomUUID();
        var playerB = UUID.randomUUID();
        var playerC = UUID.randomUUID();
        var sessionA = register(gameId, playerA);
        var sessionB = register(gameId, playerB);
        var sessionC = register(gameId, playerC);

        fanOut.fanOut(message(gameId, "ScoresUpdated", "{\"updates\":[{},{}]}"));
        fanOut.fanOut(message(gameId, "ObjectiveMarksBanked", """
                {"gameId":"%s","eraNumber":1,"marks":[
                    {"playerId":"%s","delta":1,"total":1,"reason":"PRIVATE"},
                    {"playerId":"%s","delta":0,"total":0}
                ]}
                """.formatted(gameId, playerA, playerB)));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            assertThat(sessionA.messages()).hasSize(1);
            assertThat(sessionB.messages()).hasSize(1);
            assertThat(sessionC.messages()).hasSize(1);
        });
        var bank = sessionA.messages().getFirst().payload();
        assertThat(bank.get("marks").get(0).has("reason")).isFalse();
        assertThat(sessionB.messages().getFirst().payload()).isEqualTo(bank);
        assertThat(sessionC.messages().getFirst().payload()).isEqualTo(bank);
    }

    private CapturingDelivery register(UUID gameId, UUID playerId) {
        var delivery = new CapturingDelivery();
        var session = new NotificationSession(
                UUID.randomUUID().toString(), new NotificationRecipient(gameId, playerId), delivery, 256);
        session.activate(new NotificationMessage("SNAPSHOT", null, null, null));
        delivery.messages.clear();
        sessions.register(session);
        return delivery;
    }

    private static Message<Object> message(UUID gameId, String eventType, String payload) {
        return MessageBuilder.withPayload((Object) payload.getBytes())
                .setHeader("gameId", gameId.toString())
                .setHeader("eventType", eventType)
                .build();
    }

    private static final class CapturingDelivery implements NotificationDeliveryPort {
        private final List<NotificationMessage> messages = new CopyOnWriteArrayList<>();

        @Override
        public void send(NotificationMessage message) {
            messages.add(message);
        }

        List<NotificationMessage> messages() {
            return messages;
        }
    }
}
