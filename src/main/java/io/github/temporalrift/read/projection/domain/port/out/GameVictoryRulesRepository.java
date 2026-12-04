package io.github.temporalrift.read.projection.domain.port.out;

import java.util.Optional;
import java.util.UUID;

import io.github.temporalrift.read.projection.domain.model.VictoryRules;

/** Stores each game's victory rules, fixed for the game's life by its start fact. */
public interface GameVictoryRulesRepository {

    Optional<VictoryRules> findByGameId(UUID gameId);

    /** Stores the rules unless the game already has some: a redelivered start fact changes nothing. */
    void saveIfAbsent(VictoryRules rules);
}
