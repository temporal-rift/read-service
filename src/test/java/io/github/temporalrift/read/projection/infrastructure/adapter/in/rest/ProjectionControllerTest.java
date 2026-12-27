package io.github.temporalrift.read.projection.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import io.github.temporalrift.read.ParticipantFixtures;
import io.github.temporalrift.read.projection.application.port.in.GameProjectionNotReadyException;
import io.github.temporalrift.read.projection.application.port.in.GetGameHistoryUseCase;
import io.github.temporalrift.read.projection.application.port.in.GetPlayerGameStateUseCase;
import io.github.temporalrift.read.projection.domain.model.GamePlayer;
import io.github.temporalrift.read.projection.domain.model.Phase;
import io.github.temporalrift.read.shared.PlayerPrincipal;
import io.github.temporalrift.read.shared.infrastructure.config.PlayerAuthenticationToken;

@ExtendWith(MockitoExtension.class)
class ProjectionControllerTest {

    @Mock
    private GetPlayerGameStateUseCase getPlayerGameStateUseCase;

    @Mock
    private GetGameHistoryUseCase getGameHistoryUseCase;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getGameState_withNoRosterYetReturnsRetryableFailure() {
        var gameId = UUID.randomUUID();
        var playerId = UUID.randomUUID();
        authenticate(playerId);
        given(getPlayerGameStateUseCase.get(gameId, playerId)).willReturn(result(gameId, List.of()));
        var controller = new ProjectionController(getPlayerGameStateUseCase, getGameHistoryUseCase);

        assertThatThrownBy(() -> controller.getGameState(gameId))
                .isInstanceOf(GameProjectionNotReadyException.class)
                .hasMessage("Game state is not ready. Retry shortly.");
    }

    @Test
    void getGameState_withRosterMapsTheParticipantView() {
        var gameId = UUID.randomUUID();
        var playerId = UUID.randomUUID();
        authenticate(playerId);
        given(getPlayerGameStateUseCase.get(gameId, playerId))
                .willReturn(result(gameId, List.of(new GamePlayer(playerId, true, null))));
        var controller = new ProjectionController(getPlayerGameStateUseCase, getGameHistoryUseCase);

        var response = controller.getGameState(gameId);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getPlayers()).hasSize(1);
    }

    private static GetPlayerGameStateUseCase.Result result(UUID gameId, List<GamePlayer> players) {
        return ParticipantFixtures.withRules(
                new GetPlayerGameStateUseCase.Result(
                        gameId, 1, Phase.LOBBY, null, List.of(), null, List.of(), players, List.of()),
                3);
    }

    private static void authenticate(UUID playerId) {
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new PlayerAuthenticationToken(new PlayerPrincipal(playerId)));
        SecurityContextHolder.setContext(context);
    }
}
