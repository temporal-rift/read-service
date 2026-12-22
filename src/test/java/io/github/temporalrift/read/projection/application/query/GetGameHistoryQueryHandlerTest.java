package io.github.temporalrift.read.projection.application.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.github.temporalrift.read.projection.application.port.in.GetGameHistoryUseCase;
import io.github.temporalrift.read.projection.domain.model.CascadedEvent;
import io.github.temporalrift.read.projection.domain.model.DealtCard;
import io.github.temporalrift.read.projection.domain.model.EventOutcome;
import io.github.temporalrift.read.projection.domain.model.GameHistoryNotFoundException;
import io.github.temporalrift.read.projection.domain.model.GameHistoryProjection;
import io.github.temporalrift.read.projection.domain.model.HistoryEventDefinition;
import io.github.temporalrift.read.projection.domain.port.out.GameHistoryRepository;
import io.github.temporalrift.read.projection.domain.port.out.GameProjectionRepository;

@ExtendWith(MockitoExtension.class)
class GetGameHistoryQueryHandlerTest {

    @Mock
    GameHistoryRepository histories;

    @Mock
    GameProjectionRepository games;

    @InjectMocks
    GetGameHistoryQueryHandler handler;

    private final UUID gameId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();

    @Test
    void get_singleEra_materializesResolvedOutcome() {
        var eventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        given(histories.findByGameId(gameId))
                .willReturn(List.of(history(1, eventId, outcomeId).recordResolvedOutcome(eventId, outcomeId)));

        var result = handler.get(gameId, playerId);

        assertThat(result.eras()).hasSize(1);
        assertThat(result.eras().getFirst().outcomes().getFirst().winningOutcomeDescription())
                .isEqualTo("Outcome 1");
    }

    @Test
    void get_cascade_materializesEventAndCount() {
        var eventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        given(histories.findByGameId(gameId))
                .willReturn(List.of(
                        history(1, eventId, outcomeId).recordCascade(eventId).close(1)));

        var era = handler.get(gameId, playerId).eras().getFirst();

        assertThat(era.paradoxesCascaded()).isEqualTo(1);
        assertThat(era.cascadedEvents()).extracting(CascadedEvent::eventId).containsExactly(eventId);
    }

    @Test
    void get_multiEra_sortsAscending() {
        var firstEvent = UUID.randomUUID();
        var secondEvent = UUID.randomUUID();
        given(histories.findByGameId(gameId))
                .willReturn(
                        List.of(history(2, secondEvent, UUID.randomUUID()), history(1, firstEvent, UUID.randomUUID())));

        assertThat(handler.get(gameId, playerId).eras())
                .extracting(GetGameHistoryUseCase.EraResult::eraNumber)
                .containsExactly(1, 2);
    }

    @Test
    void get_partialCorrelation_omitsIncompleteChildren() {
        var incomplete = GameHistoryProjection.empty(gameId, 1)
                .recordResolvedOutcome(UUID.randomUUID(), UUID.randomUUID())
                .recordCascade(UUID.randomUUID());
        given(histories.findByGameId(gameId)).willReturn(List.of(incomplete));

        var era = handler.get(gameId, playerId).eras().getFirst();

        assertThat(era.outcomes()).isEmpty();
        assertThat(era.cascadedEvents()).isEmpty();
    }

    @Test
    void get_noRows_throwsHistoryNotFound() {
        given(histories.findByGameId(gameId)).willReturn(List.of());

        assertThatThrownBy(() -> handler.get(gameId, playerId))
                .isInstanceOf(GameHistoryNotFoundException.class)
                .hasMessageContaining(gameId.toString());
    }

    @Test
    void get_callerHasDealtHand_returnsOwnHand() {
        var card = new DealtCard(UUID.randomUUID(), "PUSH");
        var withHand = GameHistoryProjection.empty(gameId, 1).recordDealtHand(playerId, List.of(card));
        given(histories.findByGameId(gameId)).willReturn(List.of(withHand));

        var era = handler.get(gameId, playerId).eras().getFirst();

        assertThat(era.myHand()).containsExactly(card);
    }

    @Test
    void get_otherPlayerHasDealtHand_neverReturnsTheirCards() {
        var otherPlayerId = UUID.randomUUID();
        var otherPlayersCard = new DealtCard(UUID.randomUUID(), "SCAN");
        var withOtherPlayerHand =
                GameHistoryProjection.empty(gameId, 1).recordDealtHand(otherPlayerId, List.of(otherPlayersCard));
        given(histories.findByGameId(gameId)).willReturn(List.of(withOtherPlayerHand));

        var era = handler.get(gameId, playerId).eras().getFirst();

        assertThat(era.myHand()).isEmpty();
    }

    private GameHistoryProjection history(int eraNumber, UUID eventId, UUID outcomeId) {
        return GameHistoryProjection.empty(gameId, eraNumber)
                .mergeEventDefinitions(List.of(new HistoryEventDefinition(
                        eventId,
                        0,
                        "Event " + eraNumber,
                        List.of(new EventOutcome(outcomeId, "Outcome " + eraNumber, 34)))));
    }
}
