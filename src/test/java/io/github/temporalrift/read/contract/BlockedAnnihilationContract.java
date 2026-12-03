package io.github.temporalrift.read.contract;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.github.temporalrift.read.projection.domain.model.BlockedAnnihilation;
import io.github.temporalrift.read.projection.domain.port.out.BlockedAnnihilationRepository;

public abstract class BlockedAnnihilationContract extends PortContract {

    private final UUID playerId = UUID.randomUUID();

    protected abstract BlockedAnnihilationRepository port();

    @Test
    void factsAreReadBackForTheirPlayerAndEraOnlyAndARedeliveryStoresNothingNew() {
        var first = new BlockedAnnihilation(gameId, playerId, 2, 1);
        var second = new BlockedAnnihilation(gameId, playerId, 2, 3);
        inTransaction(() -> {
            port().saveIfAbsent(first);
            port().saveIfAbsent(first);
            port().saveIfAbsent(second);
            port().saveIfAbsent(new BlockedAnnihilation(gameId, playerId, 1, 1));
            port().saveIfAbsent(new BlockedAnnihilation(gameId, UUID.randomUUID(), 2, 1));
        });

        assertThat(inTransaction(() -> port().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2)))
                .containsExactlyInAnyOrder(first, second);
    }

    @Test
    void deleteByGameIdAndEraNumberRemovesOnlyThatEra() {
        var kept = new BlockedAnnihilation(gameId, playerId, 1, 2);
        inTransaction(() -> {
            port().saveIfAbsent(kept);
            port().saveIfAbsent(new BlockedAnnihilation(gameId, playerId, 2, 2));
        });

        inTransaction(() -> port().deleteByGameIdAndEraNumber(gameId, 2));

        assertThat(inTransaction(() -> port().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2)))
                .isEmpty();
        assertThat(inTransaction(() -> port().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 1)))
                .containsExactly(kept);
    }

    @Test
    void deleteByGameIdRemovesEveryEra() {
        inTransaction(() -> {
            port().saveIfAbsent(new BlockedAnnihilation(gameId, playerId, 1, 1));
            port().saveIfAbsent(new BlockedAnnihilation(gameId, playerId, 2, 1));
        });

        inTransaction(() -> port().deleteByGameId(gameId));

        assertThat(inTransaction(() -> port().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 1)))
                .isEmpty();
        assertThat(inTransaction(() -> port().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2)))
                .isEmpty();
    }
}
