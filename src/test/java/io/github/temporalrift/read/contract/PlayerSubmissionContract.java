package io.github.temporalrift.read.contract;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.github.temporalrift.read.projection.domain.model.PlayerSubmission;
import io.github.temporalrift.read.projection.domain.model.PlayerSubmission.SubmissionChoice;
import io.github.temporalrift.read.projection.domain.model.PlayerSubmission.SubmissionWindow;
import io.github.temporalrift.read.projection.domain.model.PlayerSubmission.SubmittedCard;
import io.github.temporalrift.read.projection.domain.port.out.PlayerSubmissionRepository;

public abstract class PlayerSubmissionContract extends PortContract {

    private final UUID playerId = UUID.randomUUID();

    protected abstract PlayerSubmissionRepository port();

    @Test
    void submissionsOfAPlayerAreOrderedByWindow() {
        var declaration = decision(playerId, 1, SubmissionWindow.DECLARATION);
        var paradox = decision(playerId, 1, SubmissionWindow.PARADOX_RESOLUTION);
        inTransaction(() -> {
            port().upsert(paradox);
            port().upsert(declaration);
        });

        assertThat(inTransaction(() -> port().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 1)))
                .containsExactly(declaration, paradox);
    }

    @Test
    void aSubmissionKeepsItsCardDetail() {
        var submission = new PlayerSubmission(
                gameId,
                playerId,
                1,
                SubmissionWindow.PARADOX_RESOLUTION,
                SubmissionChoice.CARD,
                new SubmittedCard(UUID.randomUUID(), "STABILIZE", "II", null),
                new PlayerSubmission.Targets(UUID.randomUUID(), UUID.randomUUID()));

        inTransaction(() -> port().upsert(submission));

        assertThat(inTransaction(() -> port().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 1)))
                .containsExactly(submission);
    }

    @Test
    void upsertReplacesTheDecisionOfTheSameSlot() {
        inTransaction(() -> port().upsert(decision(playerId, 1, SubmissionWindow.PARADOX_RESOLUTION)));

        var card = new PlayerSubmission(
                gameId,
                playerId,
                1,
                SubmissionWindow.PARADOX_RESOLUTION,
                SubmissionChoice.CARD,
                new SubmittedCard(UUID.randomUUID(), "STABILIZE", "I", null),
                null);
        inTransaction(() -> port().upsert(card));

        assertThat(inTransaction(() -> port().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 1)))
                .containsExactly(card);
    }

    @Test
    void submittedPlayersAreThoseWithADecisionInTheSlot() {
        var other = UUID.randomUUID();
        inTransaction(() -> {
            port().upsert(decision(playerId, 1, SubmissionWindow.PARADOX_RESOLUTION));
            port().upsert(decision(other, 1, SubmissionWindow.PARADOX_RESOLUTION));
            port().upsert(decision(UUID.randomUUID(), 2, SubmissionWindow.PARADOX_RESOLUTION));
            port().upsert(decision(UUID.randomUUID(), 1, SubmissionWindow.DECLARATION));
        });

        assertThat(inTransaction(() -> port().findSubmittedPlayerIds(gameId, 1, SubmissionWindow.PARADOX_RESOLUTION)))
                .containsExactlyInAnyOrder(playerId, other);
        assertThat(inTransaction(() -> port().findSubmittedPlayerIds(gameId, 1, SubmissionWindow.DECLARATION)))
                .hasSize(1);
        assertThat(inTransaction(
                        () -> port().findSubmittedPlayerIds(otherGameId, 1, SubmissionWindow.PARADOX_RESOLUTION)))
                .isEmpty();
    }

    @Test
    void deletesRemoveOnlyTheRequestedScope() {
        var era1 = decision(playerId, 1, SubmissionWindow.DECLARATION);
        var era2 = decision(playerId, 2, SubmissionWindow.DECLARATION);
        inTransaction(() -> {
            port().upsert(era1);
            port().upsert(era2);
        });

        inTransaction(() -> port().deleteByGameIdAndEraNumber(gameId, 1));
        assertThat(inTransaction(() -> port().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 1)))
                .isEmpty();
        assertThat(inTransaction(() -> port().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2)))
                .containsExactly(era2);

        inTransaction(() -> port().deleteByGameId(gameId));
        assertThat(inTransaction(() -> port().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2)))
                .isEmpty();
    }

    private PlayerSubmission decision(UUID player, int eraNumber, SubmissionWindow window) {
        return new PlayerSubmission(
                gameId,
                player,
                eraNumber,
                window,
                window == SubmissionWindow.PARADOX_RESOLUTION ? SubmissionChoice.PASS : null);
    }
}
