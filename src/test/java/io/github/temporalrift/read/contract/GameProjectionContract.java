package io.github.temporalrift.read.contract;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;

import io.github.temporalrift.read.projection.domain.model.GameProjection;
import io.github.temporalrift.read.projection.domain.model.ParadoxClosures;
import io.github.temporalrift.read.projection.domain.model.Phase;
import io.github.temporalrift.read.projection.domain.port.out.GameProjectionRepository;

public abstract class GameProjectionContract extends PortContract {

    protected abstract GameProjectionRepository port();

    @Test
    void terminalEvidenceSurvivesASeparateTransaction() {
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var closed = new ParadoxClosures().resolve(1, List.of(first)).complete(2);
        inTransaction(() -> {
            port().findByGameIdForUpdate(gameId);
            port().saveParadoxClosures(gameId, closed);
        });
        var restored = inTransaction(() -> port().paradoxClosures(gameId)).orElseThrow();
        assertThat(restored.pending(1, List.of(first, second))).containsExactly(second);
        assertThat(restored.pending(2, List.of(first, second))).isEmpty();
        assertThat(restored.pending(3, List.of(first, second))).containsExactly(first, second);
    }

    @Test
    void olderWritersCannotReopenClosedDecisionsForReadersOrWriters() {
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var deadline = Instant.parse("2026-08-15T00:00:00Z");
        var closures = new ParadoxClosures().resolve(1, List.of(first));
        inTransaction(() -> {
            port().findByGameIdForUpdate(gameId);
            port().saveParadoxClosures(gameId, closures);
        });
        inTransaction(() -> port().save(new GameProjection(
                gameId, 1, Phase.PARADOX_RESOLUTION, List.of(first, second), null, 3, null, deadline, 0, null)));
        var partial = inTransaction(() -> port().findByGameId(gameId)).orElseThrow();
        assertThat(partial.pendingParadoxIds()).containsExactly(second);
        assertThat(partial.paradoxResolutionExpiresAt()).isEqualTo(deadline);
        inTransaction(() -> port().saveParadoxClosures(gameId, closures.complete(1)));
        var closed = inTransaction(() -> port().findByGameIdForUpdate(gameId)).orElseThrow();
        assertThat(closed.phase()).isEqualTo(Phase.RESOLUTION);
        assertThat(closed.pendingParadoxIds()).isEmpty();
        assertThat(closed.currentRoundNumber()).isNull();
        assertThat(closed.paradoxResolutionExpiresAt()).isNull();
        assertThat(inTransaction(() -> port().findByGameId(gameId))).contains(closed);
    }

    @Test
    void anUnknownGameHasNoProjection() {
        assertThat(inTransaction(() -> port().findByGameId(gameId))).isEmpty();
    }

    @Test
    void aSavedProjectionIsReadBackWithItsFirstRevision() {
        var paradoxId = UUID.randomUUID();
        var expiresAt = Instant.parse("2026-08-15T00:00:00Z");

        inTransaction(() -> port().save(projection(gameId, 1, Phase.ACTION_ROUND_1, List.of(paradoxId), expiresAt)));

        var read = inTransaction(() -> port().findByGameId(gameId)).orElseThrow();
        assertThat(read.eraNumber()).isEqualTo(1);
        assertThat(read.phase()).isEqualTo(Phase.ACTION_ROUND_1);
        assertThat(read.pendingParadoxIds()).containsExactly(paradoxId);
        assertThat(read.actionRoundExpiresAt()).isEqualTo(expiresAt);
        assertThat(read.revision()).isZero();
        assertThat(read.lastUpdatedAt()).isNotNull();
    }

    @Test
    void pendingParadoxesKeepTheirOrderAcrossSavesAndRemovals() {
        var middle = UUID.randomUUID();
        // HIGH sorts after LOW in every uuid order, so a store that sorted the ids would read them back reordered.
        inTransaction(
                () -> port().save(projection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(HIGH, middle, LOW), null)));
        assertThat(inTransaction(() -> port().findByGameId(gameId))
                        .orElseThrow()
                        .pendingParadoxIds())
                .containsExactly(HIGH, middle, LOW);

        inTransaction(() -> port().save(projection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(HIGH, LOW), null)));

        assertThat(inTransaction(() -> port().findByGameId(gameId))
                        .orElseThrow()
                        .pendingParadoxIds())
                .containsExactly(HIGH, LOW);
    }

    @Test
    void cascadedEventsKeepTheirFirstCascadeOrderAcrossSaves() {
        // HIGH sorts after LOW in every uuid order, so a store that sorted the ids would read them back reordered.
        inTransaction(() -> port().save(new GameProjection(
                gameId,
                1,
                Phase.RESOLUTION,
                List.of(),
                null,
                null,
                null,
                null,
                0,
                null,
                List.of(),
                List.of(HIGH, LOW),
                null)));
        assertThat(inTransaction(() -> port().findByGameId(gameId))
                        .orElseThrow()
                        .cascadedEventIds())
                .containsExactly(HIGH, LOW);

        inTransaction(() -> port().save(new GameProjection(
                gameId,
                2,
                Phase.RESOLUTION,
                List.of(),
                null,
                null,
                null,
                null,
                1,
                null,
                List.of(),
                List.of(HIGH),
                null)));

        assertThat(inTransaction(() -> port().findByGameId(gameId))
                        .orElseThrow()
                        .cascadedEventIds())
                .containsExactly(HIGH);
    }

    @Test
    void savingTheUnchangedLockedGameRefreshesItsPersistedMarker() {
        inTransaction(() -> port().save(projection(gameId, 1, Phase.ERA_START, List.of(), null)));
        var before = inTransaction(() -> port().findByGameId(gameId)).orElseThrow();
        inTransaction(() -> {
            var locked = port().findByGameIdForUpdate(gameId).orElseThrow();
            port().save(locked);
        });
        var after = inTransaction(() -> port().findByGameId(gameId)).orElseThrow();
        assertThat(after.revision()).isEqualTo(before.revision() + 1);
        assertThat(after.lastUpdatedAt()).isAfterOrEqualTo(before.lastUpdatedAt());
    }

    @Test
    void everySaveAdvancesTheRevision() {
        inTransaction(() -> port().save(projection(gameId, 1, Phase.ERA_START, List.of(), null)));

        inTransaction(() -> port().save(projection(gameId, 2, Phase.RESOLUTION, List.of(), null)));

        var read = inTransaction(() -> port().findByGameId(gameId)).orElseThrow();
        assertThat(read.revision()).isEqualTo(1);
        assertThat(read.eraNumber()).isEqualTo(2);
        assertThat(read.phase()).isEqualTo(Phase.RESOLUTION);
    }

    @Test
    void lockingAnUnknownGameCreatesTheAnchorProjection() {
        var anchor = inTransaction(() -> port().findByGameIdForUpdate(gameId)).orElseThrow();

        assertThat(anchor.gameId()).isEqualTo(gameId);
        assertThat(anchor.eraNumber()).isZero();
        assertThat(anchor.phase()).isEqualTo(Phase.LOBBY);
        assertThat(anchor.revision()).isZero();
        assertThat(inTransaction(() -> port().findByGameId(gameId))).isPresent();
    }

    @Test
    void lockingAKnownGameReadsItsProjectionUnchanged() {
        inTransaction(() -> port().save(projection(gameId, 3, Phase.RESOLUTION, List.of(), null)));

        var locked = inTransaction(() -> port().findByGameIdForUpdate(gameId)).orElseThrow();

        assertThat(locked.eraNumber()).isEqualTo(3);
    }

    @Test
    void aSecondTransactionLockingTheSameGameWaitsForTheFirstToEnd() throws Exception {
        var locked = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var first = CompletableFuture.runAsync(() -> inTransaction(() -> {
            port().findByGameIdForUpdate(gameId);
            locked.countDown();
            await(release);
        }));
        assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();

        var second = CompletableFuture.runAsync(() -> inTransaction(() -> port().findByGameIdForUpdate(gameId)));

        try {
            second.get(1, TimeUnit.SECONDS);
            throw new AssertionError("The second transaction should still be waiting for the lock");
        } catch (TimeoutException _) {
            release.countDown();
        }
        second.get(10, TimeUnit.SECONDS);
        first.get(10, TimeUnit.SECONDS);
    }

    @Test
    void lockingOneGameDoesNotBlockAnother() throws Exception {
        var locked = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var first = CompletableFuture.runAsync(() -> inTransaction(() -> {
            port().findByGameIdForUpdate(gameId);
            locked.countDown();
            await(release);
        }));
        assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();

        CompletableFuture.runAsync(() -> inTransaction(() -> port().findByGameIdForUpdate(otherGameId)))
                .get(10, TimeUnit.SECONDS);

        release.countDown();
        first.get(10, TimeUnit.SECONDS);
    }

    private static GameProjection projection(
            UUID gameId, int era, Phase phase, List<UUID> paradoxes, Instant expiresAt) {
        return new GameProjection(
                gameId, era, phase, paradoxes, null, 1, expiresAt, null, 0, Instant.now(), List.of(), List.of(), null);
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(15, TimeUnit.SECONDS);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
    }
}
