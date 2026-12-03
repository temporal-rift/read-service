package io.github.temporalrift.read.projection.infrastructure.adapter.out.persistence;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import io.github.temporalrift.read.projection.domain.model.BlockedAnnihilation;

@Entity
@Table(
        name = "game_blocked_annihilation",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_game_blocked_annihilation_identity",
                        columnNames = {"game_id", "player_id", "era_number", "round_number"}))
class BlockedAnnihilationEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @Column(name = "player_id", nullable = false)
    private UUID playerId;

    @Column(name = "era_number", nullable = false)
    private int eraNumber;

    @Column(name = "round_number", nullable = false)
    private int roundNumber;

    protected BlockedAnnihilationEntity() {}

    private BlockedAnnihilationEntity(UUID id, BlockedAnnihilation blocked) {
        this.id = id;
        this.gameId = blocked.gameId();
        this.playerId = blocked.playerId();
        this.eraNumber = blocked.eraNumber();
        this.roundNumber = blocked.roundNumber();
    }

    static BlockedAnnihilationEntity fromDomain(UUID id, BlockedAnnihilation blocked) {
        return new BlockedAnnihilationEntity(id, blocked);
    }

    BlockedAnnihilation toDomain() {
        return new BlockedAnnihilation(gameId, playerId, eraNumber, roundNumber);
    }
}
