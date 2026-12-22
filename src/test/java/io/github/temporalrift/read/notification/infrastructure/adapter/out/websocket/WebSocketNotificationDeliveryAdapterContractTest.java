package io.github.temporalrift.read.notification.infrastructure.adapter.out.websocket;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.read.contract.NotificationDeliveryContract;
import io.github.temporalrift.read.notification.domain.port.out.NotificationDeliveryPort;

class WebSocketNotificationDeliveryAdapterContractTest extends NotificationDeliveryContract {

    @Test
    void temporaryProjectionLagClosesWithTryAgainLater() throws IOException {
        var socket = mock(WebSocketSession.class);
        new WebSocketNotificationDeliveryAdapter(socket, new ObjectMapper()).retryLater();
        verify(socket).close(argThat(status -> status.getCode() == 1013));
    }

    @Override
    protected NotificationDeliveryPort delivery() {
        return new WebSocketNotificationDeliveryAdapter(mock(WebSocketSession.class), new ObjectMapper());
    }
}
