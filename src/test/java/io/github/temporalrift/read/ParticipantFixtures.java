package io.github.temporalrift.read;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import io.github.temporalrift.read.projection.application.port.in.GetPlayerGameStateUseCase.Result;
import io.github.temporalrift.read.projection.domain.model.ObjectiveBoard;
import io.github.temporalrift.read.projection.domain.model.PendingHandCard;
import io.github.temporalrift.read.projection.domain.model.PendingHandSelection;
import io.github.temporalrift.read.projection.domain.model.RoundActionMode;

public final class ParticipantFixtures {
    private ParticipantFixtures() {}

    public static PendingHandSelection offer(PendingHandCard first, int keep, Instant expiresAt) {
        var cards = IntStream.rangeClosed(1, Math.max(7, first.dealSlot()))
                .mapToObj(slot ->
                        slot == first.dealSlot() ? first : new PendingHandCard(UUID.randomUUID(), "PUSH", "I", slot))
                .toList();
        return new PendingHandSelection(cards, keep, expiresAt);
    }

    public static Result withRules(Result result, int maxEras) {
        var objectives = new ObjectiveBoard.View(
                new ObjectiveBoard.Rules(maxEras, 1), List.of(), List.of(), null, null, null, List.of(), Map.of(), 0);
        return new Result(
                result.gameId(),
                result.eraNumber(),
                result.phase(),
                result.myFaction(),
                result.myHand(),
                result.pendingHandSelection(),
                result.myRevealedIntel(),
                result.players(),
                result.activeEvents(),
                result.lastRoundSummary(),
                result.myJammedUntilRound(),
                result.chain(),
                result.revision(),
                result.lastUpdatedAt(),
                result.roundNumber(),
                result.handSelectionExpiresAt(),
                result.actionRoundExpiresAt(),
                result.declarationExpiresAt(),
                result.paradoxResolutionExpiresAt(),
                result.declarationOpen(),
                result.myEligibleDeclarationModes(),
                result.paradoxOpen(),
                result.openParadoxes(),
                result.publicBands(),
                result.declarations(),
                result.exposeFacts(),
                result.mySubmissions(),
                result.terminalResult(),
                result.myForesightPreview(),
                result.paradoxResolutionProgress(),
                result.affectedEventIds(),
                result.cascadedEventIds(),
                result.myEligibleResolutionCards(),
                result.mySpecialAvailability(),
                RoundActionMode.TWO_SLOT,
                result.myRoundPlan(),
                result.readyPlayerIds(),
                objectives);
    }
}
