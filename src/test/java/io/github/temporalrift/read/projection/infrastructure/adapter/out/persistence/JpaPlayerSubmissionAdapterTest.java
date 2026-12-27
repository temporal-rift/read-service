package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import io.github.temporalrift.read.projection.domain.model.PlayerSubmission;
import io.github.temporalrift.read.projection.domain.model.PlayerSubmission.SubmissionChoice;
import io.github.temporalrift.read.projection.domain.model.PlayerSubmission.SubmissionWindow;

@ExtendWith(MockitoExtension.class)
class JpaPlayerSubmissionAdapterTest {

    @Mock
    PlayerSubmissionJpaRepository repository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final UUID gameId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();
    private JpaPlayerSubmissionAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new JpaPlayerSubmissionAdapter(repository, objectMapper);
    }

    @Test
    void upsert_savesParadoxCardAndTarget() {
        var cardId = UUID.randomUUID();
        var eventId = UUID.randomUUID();
        var submission = new PlayerSubmission(
                gameId,
                playerId,
                2,
                SubmissionWindow.PARADOX_RESOLUTION,
                SubmissionChoice.CARD,
                new PlayerSubmission.SubmittedCard(cardId, "STABILIZE", "II", null),
                new PlayerSubmission.Targets(eventId, null));
        given(repository.findByGameIdAndPlayerIdAndEraNumberAndSubmissionWindow(
                        gameId, playerId, 2, "PARADOX_RESOLUTION"))
                .willReturn(Optional.empty());

        adapter.upsert(submission);

        var entityCaptor = ArgumentCaptor.forClass(PlayerSubmissionEntity.class);
        then(repository).should().save(entityCaptor.capture());
        assertThat(entityCaptor.getValue().toDomain(objectMapper)).isEqualTo(submission);
    }

    @Test
    void upsert_storesADeclarationWithoutAChoice() {
        var submission = new PlayerSubmission(gameId, playerId, 2, SubmissionWindow.DECLARATION, null);
        given(repository.findByGameIdAndPlayerIdAndEraNumberAndSubmissionWindow(gameId, playerId, 2, "DECLARATION"))
                .willReturn(Optional.empty());

        adapter.upsert(submission);

        var entityCaptor = ArgumentCaptor.forClass(PlayerSubmissionEntity.class);
        then(repository).should().save(entityCaptor.capture());
        assertThat(entityCaptor.getValue().toDomain(objectMapper)).isEqualTo(submission);
    }

    @Test
    void upsert_updatesTheExistingSlotInsteadOfAddingAnother() {
        var original =
                new PlayerSubmission(gameId, playerId, 2, SubmissionWindow.PARADOX_RESOLUTION, SubmissionChoice.PASS);
        var replacement = new PlayerSubmission(
                gameId,
                playerId,
                2,
                SubmissionWindow.PARADOX_RESOLUTION,
                SubmissionChoice.CARD,
                new PlayerSubmission.SubmittedCard(UUID.randomUUID(), "STABILIZE", "II", null),
                null);
        var existing = PlayerSubmissionEntity.fromDomain(UUID.randomUUID(), original, objectMapper);
        given(repository.findByGameIdAndPlayerIdAndEraNumberAndSubmissionWindow(
                        gameId, playerId, 2, "PARADOX_RESOLUTION"))
                .willReturn(Optional.of(existing));

        adapter.upsert(replacement);

        then(repository).should(never()).save(ArgumentMatchers.any());
        assertThat(existing.toDomain(objectMapper)).isEqualTo(replacement);
    }

    @Test
    void findByGameIdAndPlayerIdAndEraNumber_readsStoredSubmissionsInWindowOrder() {
        var declaration = new PlayerSubmission(gameId, playerId, 2, SubmissionWindow.DECLARATION, null);
        var handSelection = new PlayerSubmission(gameId, playerId, 2, SubmissionWindow.HAND_SELECTION, null);
        given(repository.findByGameIdAndPlayerIdAndEraNumberOrderBySubmissionWindowAsc(gameId, playerId, 2))
                .willReturn(List.of(
                        PlayerSubmissionEntity.fromDomain(UUID.randomUUID(), declaration, objectMapper),
                        PlayerSubmissionEntity.fromDomain(UUID.randomUUID(), handSelection, objectMapper)));

        assertThat(adapter.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .containsExactly(declaration, handSelection);
    }

    @Test
    void deletes_delegateTheirKeys() {
        adapter.deleteByGameIdAndEraNumber(gameId, 2);
        adapter.deleteByGameId(gameId);

        then(repository).should().deleteByGameIdAndEraNumber(gameId, 2);
        then(repository).should().deleteByGameId(gameId);
        verifyNoMoreInteractions(repository);
    }
}
