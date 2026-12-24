package io.github.temporalrift.read.projection.infrastructure.adapter.in.kafka;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActionRoundClosedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActionRoundPassedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActionRoundStartedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActivistDeclarationRecordedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardPlayedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.DeclarationOptionsOfferedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.DeclarationWindowOpenedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ExposeBehaviorChangedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ExposeSignatureRevealedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.HandCardInterceptedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.InfluenceTracedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ParadoxResolutionCardPlayedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ParadoxResolutionCardsOfferedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ParadoxResolutionPassedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.PlayerJammedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.RoundActionModeSelectedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.RoundParticipantReadyPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.RoundSummaryPublishedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.SpecialActionAvailabilityReportedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.SpecialActionPlayedPayload;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.EraStandingsUpdatedPayload;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.ObjectiveMarksBankedPayload;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.ScoresUpdatedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.EraEndedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.EraStartedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.EventsDrawnPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.FactionAssignedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.FactionRevealedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.ForesightRevealedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.GameEndedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.GameStartedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.HandDealtPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.HandSelectedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.HandSelectionOrigin;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.PlayerAbandonedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.PlayerDisconnectedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.ResolutionStartedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.TimelineCollapsedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.TimelineStabilizedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.WinCondition;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.WinConditionMetPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.AdjustedBandsPublishedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.AnnihilationResolvedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainBrokenPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainCompletedChainLink;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainCompletedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkAddedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkInvalidatedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkThreadedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainReAnchoredPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ConfirmedConnection;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.EraOpeningPublishedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.EraResolutionCompletedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ForesightReservationChangedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ForesightWritingStateChangedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.OutcomeAppliedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.OutcomeTarget;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxCascadedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxDetectedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxResolutionPhaseStartedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxResolvedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ProbabilityStateRevealedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.PublicChainState;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.PublicChainStatus;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.WeaverConnectionStatePublishedPayload;
import io.github.temporalrift.read.projection.application.ProjectionRepositories;
import io.github.temporalrift.read.projection.domain.model.BlockedAnnihilation;
import io.github.temporalrift.read.projection.domain.model.CarryOverState;
import io.github.temporalrift.read.projection.domain.model.ChainStatus;
import io.github.temporalrift.read.projection.domain.model.DeclarationOffer;
import io.github.temporalrift.read.projection.domain.model.DeclarationWindow;
import io.github.temporalrift.read.projection.domain.model.DetectedParadox;
import io.github.temporalrift.read.projection.domain.model.EventOutcome;
import io.github.temporalrift.read.projection.domain.model.ExposeFact;
import io.github.temporalrift.read.projection.domain.model.ForesightPreview;
import io.github.temporalrift.read.projection.domain.model.ForesightPreviewEvent;
import io.github.temporalrift.read.projection.domain.model.ForesightPreviewOutcome;
import io.github.temporalrift.read.projection.domain.model.GameActiveEvent;
import io.github.temporalrift.read.projection.domain.model.GameChain;
import io.github.temporalrift.read.projection.domain.model.GamePlayer;
import io.github.temporalrift.read.projection.domain.model.GameProjection;
import io.github.temporalrift.read.projection.domain.model.HandCard;
import io.github.temporalrift.read.projection.domain.model.LastRoundSummary;
import io.github.temporalrift.read.projection.domain.model.MatchPoints;
import io.github.temporalrift.read.projection.domain.model.ObjectiveBoard;
import io.github.temporalrift.read.projection.domain.model.ParadoxClosures;
import io.github.temporalrift.read.projection.domain.model.ParadoxType;
import io.github.temporalrift.read.projection.domain.model.PendingHandCard;
import io.github.temporalrift.read.projection.domain.model.PendingHandSelection;
import io.github.temporalrift.read.projection.domain.model.Phase;
import io.github.temporalrift.read.projection.domain.model.PlayerGameState;
import io.github.temporalrift.read.projection.domain.model.PlayerSubmission;
import io.github.temporalrift.read.projection.domain.model.PublicBand;
import io.github.temporalrift.read.projection.domain.model.PublicDeclaration;
import io.github.temporalrift.read.projection.domain.model.ResolutionCardOffer;
import io.github.temporalrift.read.projection.domain.model.RevealedHandCard;
import io.github.temporalrift.read.projection.domain.model.RevealedHandCardIntel;
import io.github.temporalrift.read.projection.domain.model.RevealedInfluenceIntel;
import io.github.temporalrift.read.projection.domain.model.RevealedProbabilityIntel;
import io.github.temporalrift.read.projection.domain.model.RevealedProbabilityOutcome;
import io.github.temporalrift.read.projection.domain.model.RoundActionMode;
import io.github.temporalrift.read.projection.domain.model.RoundActionSummary;
import io.github.temporalrift.read.projection.domain.model.RoundPlan;
import io.github.temporalrift.read.projection.domain.model.RoundReadiness;
import io.github.temporalrift.read.projection.domain.model.SpecialAvailability;
import io.github.temporalrift.read.projection.domain.model.SpecialAvailabilityReport;
import io.github.temporalrift.read.projection.domain.model.TerminalResult;
import io.github.temporalrift.read.projection.domain.model.VictoryRules;

/**
 * Applies each consumed event to the read models. Package-scoped to
 * {@code infrastructure.adapter.in.kafka} because it operates directly on the wire-shaped payload records —
 * matching {@code timeline-service}'s precedent of translating payload to domain-port calls inline in the
 * consuming layer, not through a separate application-layer command handler.
 */
@Component
class ProjectionEventApplier {

    private static final Logger log = LoggerFactory.getLogger(ProjectionEventApplier.class);

    private final ProjectionRepositories stores;

    ProjectionEventApplier(ProjectionRepositories stores) {
        this.stores = stores;
    }

    // Preserves rather than overwrites: a per-player event can arrive, and find-or-create a row,
    // before GameStarted does (see applyFactionAssigned). Re-initializing unconditionally here would
    // stomp that already-correct data back to defaults the instant GameStarted is finally applied,
    // silently undoing the out-of-order handling below rather than complementing it.
    void applyGameStarted(GameStartedPayload payload) {
        var game = lockGame(payload.gameId());
        var rules = payload.objectiveMarkRules();
        if (rules != null) {
            var board = stores.gameProjections().objectives(payload.gameId()).orElseGet(ObjectiveBoard::new);
            var pinned = board.pin(new ObjectiveBoard.Rules(rules.maxEras(), rules.maxMarksPerEra()));
            if (!pinned.equals(board)) {
                stores.gameProjections().saveObjectives(payload.gameId(), pinned);
                stores.gameProjections().save(game);
            }
        }
        victoryRules(payload).ifPresent(stores.victoryRules()::saveIfAbsent);
        // The roster lists the players in seat order.
        for (var seat = 0; seat < payload.players().size(); seat++) {
            var player = payload.players().get(seat);
            stores.gamePlayers()
                    .save(
                            payload.gameId(),
                            findOrCreateGamePlayer(payload.gameId(), player.playerId())
                                    .withPlayerName(player.playerName())
                                    .withSeatIndex(seat));
            stores.playerGameStates().save(findOrCreatePlayerGameState(payload.gameId(), player.playerId()));
        }
    }

    // A start fact without victory, or with a format this consumer does not know, leaves the rules absent: the field
    // is then omitted rather than guessed.
    private static Optional<VictoryRules> victoryRules(GameStartedPayload payload) {
        var victory = payload.victory();
        if (victory == null) {
            return Optional.empty();
        }
        var format = switch (victory.standingsFormat()) {
            case TOTAL -> VictoryRules.StandingsFormat.TOTAL;
            case ERA_PLACEMENT -> VictoryRules.StandingsFormat.ERA_PLACEMENT;
            case null, default -> null;
        };
        if (format == null) {
            log.warn(
                    "GameStarted for game {} carries an unknown standings format — omitting victory", payload.gameId());
            return Optional.empty();
        }
        return Optional.of(new VictoryRules(
                payload.gameId(),
                format,
                victory.placementAwards(),
                victory.normalVictory(),
                victory.winScoreThreshold()));
    }

    // Per-player events are not guaranteed to arrive after GameStarted creates the row they target —
    // IncompleteEventPublicationResubmitter can resubmit a failed send out of original order, so
    // delivery order is not a safe assumption. Find-or-create rather than skip-on-missing, matching
    // game-service's own ActionStateProjectionEventListener.onHandDealt precedent for the same race.
    void applyFactionAssigned(FactionAssignedPayload payload) {
        lockGame(payload.gameId());
        var existing = findOrCreatePlayerGameState(payload.gameId(), payload.playerId());
        stores.playerGameStates()
                .save(new PlayerGameState(
                        existing.gameId(),
                        existing.playerId(),
                        payload.faction().name(),
                        existing.myHand(),
                        existing.pendingHandSelection(),
                        existing.jammedEraNumber(),
                        existing.jammedUntilRound()));
    }

    // The suppressed player's private reveal stores the raw jam fact; whether it is still active is computed at
    // read time. Find-or-create matches applyFactionAssigned's precedent for the same out-of-order race.
    // Eras never move backward within a game, so a payload older than the last-recorded jam era can only be a
    // delayed resubmission of a stale event; applying it would wrongly revert an already-superseded jam.
    void applyPlayerJammed(PlayerJammedPayload payload) {
        lockGame(payload.gameId());
        var existing = findOrCreatePlayerGameState(payload.gameId(), payload.playerId());
        if (existing.jammedEraNumber() != null && payload.eraNumber() < existing.jammedEraNumber()) {
            log.warn("PlayerJammed for past era {} in game {} — skipping", payload.eraNumber(), payload.gameId());
            return;
        }
        stores.playerGameStates()
                .save(new PlayerGameState(
                        existing.gameId(),
                        existing.playerId(),
                        existing.myFaction(),
                        existing.myHand(),
                        existing.pendingHandSelection(),
                        payload.eraNumber(),
                        payload.jammedUntilRound()));
    }

    void applyEraStarted(EraStartedPayload payload) {
        var existing = lockGame(payload.gameId());
        if (isSupersededOrGameEnded(payload.eraNumber(), existing)
                || regressesPhaseWithinEra(existing, payload.eraNumber(), Phase.ERA_START)) {
            log.warn(
                    "EraStarted for past/ended/already-started era {} in game {} — skipping",
                    payload.eraNumber(),
                    payload.gameId());
            return;
        }
        stores.roundPlans().deleteActorPlansThroughEra(payload.gameId(), payload.eraNumber() - 1);
        trimRoundFacts(payload.gameId(), payload.eraNumber() - 1);
        stores.gameProjections()
                .save(new GameProjection(
                        payload.gameId(),
                        payload.eraNumber(),
                        Phase.ERA_START,
                        List.of(),
                        existing.lastRoundSummary(),
                        null,
                        null,
                        null,
                        existing.revision(),
                        existing.lastUpdatedAt(),
                        List.of(),
                        existing.cascadedEventIds(),
                        existing.actionMode()));
    }

    void applyEventsDrawn(EventsDrawnPayload payload) {
        var existing = lockGame(payload.gameId());
        if (isSupersededOrGameEnded(payload.eraNumber(), existing)) {
            log.warn("EventsDrawn for past/ended era {} in game {} — skipping", payload.eraNumber(), payload.gameId());
            return;
        }
        if (payload.eraNumber() > existing.eraNumber()) {
            stores.gameProjections()
                    .save(new GameProjection(
                            payload.gameId(),
                            payload.eraNumber(),
                            Phase.ERA_START,
                            List.of(),
                            existing.lastRoundSummary(),
                            null,
                            null,
                            null,
                            existing.revision(),
                            existing.lastUpdatedAt(),
                            List.of(),
                            existing.cascadedEventIds(),
                            existing.actionMode()));
        }
        // The payload lists the era's events in reveal order, carry-overs included; each keeps its payload position.
        if (payload.events().stream().allMatch(event -> event.theme() != null && event.successorThemes() != null)) {
            if (stores.gameProjections()
                    .objectives(payload.gameId())
                    .filter(board -> board.reveals().containsKey(payload.eraNumber()))
                    .isPresent()) {
                return;
            }
            updateBoard(
                    payload.gameId(),
                    board -> board.reveals()
                            .putIfAbsent(
                                    payload.eraNumber(),
                                    payload.events().stream()
                                            .map(event -> new ObjectiveBoard.Printed(
                                                    event.eventId(),
                                                    event.theme().name(),
                                                    event.successorThemes().stream()
                                                            .map(Enum::name)
                                                            .toList()))
                                            .toList()));
        }
        for (var revealIndex = 0; revealIndex < payload.events().size(); revealIndex++) {
            var event = payload.events().get(revealIndex);
            if (stores.gameActiveEvents().isResolved(payload.gameId(), event.eventId())) {
                continue;
            }
            var outcomes = event.outcomes().stream()
                    .map(o -> new EventOutcome(o.outcomeId(), o.description(), o.initialProbability()))
                    .toList();
            stores.gameActiveEvents()
                    .save(
                            payload.gameId(),
                            new GameActiveEvent(
                                    event.eventId(),
                                    revealIndex,
                                    event.title(),
                                    CarryOverState.valueOf(
                                            event.carryOverState().name()),
                                    outcomes));
        }
    }

    // HandDealt holds the unresolved pool. The last final hand remains playable until HandSelected arrives.
    void applyHandDealt(HandDealtPayload payload) {
        lockGame(payload.gameId());
        var existing = findOrCreatePlayerGameState(payload.gameId(), payload.playerId());
        var pendingCards = payload.cards().stream()
                .map(card -> new PendingHandCard(
                        card.cardInstanceId(),
                        card.cardType().name(),
                        card.grade().name(),
                        card.dealSlot()))
                .toList();
        stores.playerGameStates()
                .save(new PlayerGameState(
                        existing.gameId(),
                        existing.playerId(),
                        existing.myFaction(),
                        existing.myHand(),
                        new PendingHandSelection(pendingCards, payload.selectionExpiresAt()),
                        existing.jammedEraNumber(),
                        existing.jammedUntilRound()));
    }

    void applyHandSelected(HandSelectedPayload payload) {
        // A delayed selection for a past era must not overwrite the current hand: the era guard
        // comes first, before any write. Future-era selections still proceed — the hand they
        // carry becomes current once the projection reaches that era.
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "HandSelected")) {
            return;
        }
        var existing = findOrCreatePlayerGameState(payload.gameId(), payload.playerId());
        var spent =
                stores.roundPlans().findActorPlans(payload.gameId(), payload.playerId(), payload.eraNumber()).stream()
                        .map(RoundPlan::card)
                        .filter(Objects::nonNull)
                        .map(RoundPlan.Card::cardInstanceId)
                        .collect(Collectors.toSet());
        var hand = payload.cards().stream()
                .filter(card -> !spent.contains(card.cardInstanceId()))
                .map(card -> new HandCard(
                        card.cardInstanceId(),
                        card.cardType().name(),
                        card.grade().name()))
                .toList();
        stores.playerGameStates()
                .save(new PlayerGameState(
                        existing.gameId(),
                        existing.playerId(),
                        existing.myFaction(),
                        hand,
                        null,
                        existing.jammedEraNumber(),
                        existing.jammedUntilRound()));
        // Only the player's own decision is recoverable as a submission: an automatic
        // TIMEOUT_RANDOM selection still replaces the hand, but must not appear as an accepted
        // decision. Staleness was already rejected above.
        if (payload.selectionOrigin() == HandSelectionOrigin.PLAYER) {
            stores.playerSubmissions()
                    .upsert(new PlayerSubmission(
                            payload.gameId(),
                            payload.playerId(),
                            payload.eraNumber(),
                            null,
                            PlayerSubmission.SubmissionWindow.HAND_SELECTION,
                            null,
                            null,
                            null,
                            null));
        }
        touchRevision(payload.gameId());
    }

    private PlayerGameState findOrCreatePlayerGameState(UUID gameId, UUID playerId) {
        return stores.playerGameStates()
                .findByGameIdAndPlayerId(gameId, playerId)
                .orElseGet(() -> new PlayerGameState(gameId, playerId, null, List.of()));
    }

    void applyPlayerDisconnected(PlayerDisconnectedPayload payload) {
        setConnected(payload.gameId(), payload.playerId(), false);
    }

    void applyPlayerAbandoned(PlayerAbandonedPayload payload) {
        setConnected(payload.gameId(), payload.playerId(), false);
    }

    private void setConnected(UUID gameId, UUID playerId, boolean connected) {
        var existing = findOrCreateGamePlayer(gameId, playerId);
        stores.gamePlayers().save(gameId, existing.withConnected(connected));
    }

    private GamePlayer findOrCreateGamePlayer(UUID gameId, UUID playerId) {
        return stores.gamePlayers()
                .findByGameIdAndPlayerId(gameId, playerId)
                .orElseGet(() -> new GamePlayer(playerId, 0, true, null));
    }

    void applyEraEnded(EraEndedPayload payload) {
        var existing = lockGame(payload.gameId());
        if (isSupersededOrGameEnded(payload.eraNumber(), existing)) {
            log.warn("EraEnded for past/ended era {} in game {} — skipping", payload.eraNumber(), payload.gameId());
            return;
        }
        stores.gameProjections()
                .save(new GameProjection(
                        payload.gameId(),
                        payload.eraNumber(),
                        Phase.ERA_END,
                        List.of(),
                        existing.lastRoundSummary(),
                        null,
                        null,
                        null,
                        existing.revision(),
                        existing.lastUpdatedAt(),
                        List.of(),
                        existing.cascadedEventIds(),
                        existing.actionMode()));
        stores.revealedProbabilityIntel().deleteByGameIdAndEraNumber(payload.gameId(), payload.eraNumber());
        stores.revealedInfluenceIntel().deleteByGameIdAndEraNumber(payload.gameId(), payload.eraNumber());
        stores.revealedHandCardIntel().deleteByGameIdAndEraNumber(payload.gameId(), payload.eraNumber());
        stores.foresightPreviews().deleteByGameIdAndEraNumber(payload.gameId(), payload.eraNumber());
        clearRecoverableEraState(payload.gameId(), payload.eraNumber());
        // Resolved events are already gone; this removes the cascaded and stalled ones, which get no OutcomeApplied
        // and are listed again by the next era's EventsDrawn.
        stores.gameActiveEvents().deleteByGameId(payload.gameId());
    }

    /** Era-scoped recoverable rows never survive their era — a delayed fact must not repopulate them. */
    private void clearRecoverableEraState(UUID gameId, int eraNumber) {
        stores.publicBands().deleteByGameIdAndEraNumber(gameId, eraNumber);
        stores.publicDeclarations().deleteByGameIdAndEraNumber(gameId, eraNumber);
        stores.exposeFacts().deleteByGameIdAndEraNumber(gameId, eraNumber);
        stores.playerSubmissions().deleteByGameIdAndEraNumber(gameId, eraNumber);
        stores.roundPlans().deleteActorPlansThroughEra(gameId, eraNumber);
        trimRoundFacts(gameId, eraNumber);
        stores.blockedAnnihilations().deleteByGameIdAndEraNumber(gameId, eraNumber);
        stores.declarationWindows().deleteByGameIdAndEraNumber(gameId, eraNumber);
        stores.declarationOffers().deleteByGameIdAndEraNumber(gameId, eraNumber);
        stores.resolutionCardOffers().deleteByGameIdAndEraNumber(gameId, eraNumber);
        stores.detectedParadoxes().deleteByGameIdAndEraNumber(gameId, eraNumber);
    }

    // A winner can end the game directly from the final era without an intervening EraEnded for that
    // era, so this era's scan intel and active events would otherwise never be cleared. The intel
    // clear is game-scoped, not current-era-scoped: an out-of-order future-era reveal can be
    // persisted while the projection still lags on an earlier era, and that row must not orphan.
    void applyGameEnded(GameEndedPayload payload) {
        var existing = lockGame(payload.gameId());
        if (existing.phase() == Phase.GAME_ENDED) {
            log.warn("GameEnded already applied for game {} — skipping", payload.gameId());
            return;
        }
        var finalScores = Objects.requireNonNull(payload.finalScores(), "finalScores are required").stream()
                .map(score -> {
                    Objects.requireNonNull(score, "final score entry is required");
                    return new TerminalResult.TerminalScore(
                            Objects.requireNonNull(score.playerId(), "final score playerId is required"),
                            Objects.requireNonNull(score.faction(), "final score faction is required")
                                    .name(),
                            score.score(),
                            score.matchPoints() == null
                                    ? null
                                    : new MatchPoints(
                                            score.matchPoints().numerator(),
                                            score.matchPoints().denominator()));
                })
                .toList();
        if (payload.finalScores().stream().anyMatch(score -> score.objectiveMarks() != null)) {
            updateBoard(
                    payload.gameId(),
                    board -> payload.finalScores().stream()
                            .filter(score -> score.objectiveMarks() != null)
                            .forEach(score ->
                                    board.finalTotals().putIfAbsent(score.playerId(), score.objectiveMarks())));
        }
        var eraNumber = existing.eraNumber();
        var cascadedEventIds = existing.cascadedEventIds();
        stores.gameProjections()
                .save(new GameProjection(
                        payload.gameId(),
                        eraNumber,
                        Phase.GAME_ENDED,
                        List.of(),
                        existing.lastRoundSummary(),
                        null,
                        null,
                        null,
                        existing.revision(),
                        existing.lastUpdatedAt(),
                        List.of(),
                        cascadedEventIds,
                        existing.actionMode()));
        stores.revealedProbabilityIntel().deleteByGameId(payload.gameId());
        stores.revealedInfluenceIntel().deleteByGameId(payload.gameId());
        stores.revealedHandCardIntel().deleteByGameId(payload.gameId());
        stores.foresightPreviews().deleteByGameId(payload.gameId());
        stores.specialAvailabilities().deleteByGameId(payload.gameId());
        stores.publicBands().deleteByGameId(payload.gameId());
        stores.publicDeclarations().deleteByGameId(payload.gameId());
        stores.exposeFacts().deleteByGameId(payload.gameId());
        stores.playerSubmissions().deleteByGameId(payload.gameId());
        stores.roundPlans().deleteActorPlans(payload.gameId());
        stores.roundPlans().deleteReadiness(payload.gameId());
        stores.blockedAnnihilations().deleteByGameId(payload.gameId());
        stores.declarationWindows().deleteByGameId(payload.gameId());
        stores.declarationOffers().deleteByGameId(payload.gameId());
        stores.resolutionCardOffers().deleteByGameId(payload.gameId());
        stores.detectedParadoxes().deleteByGameId(payload.gameId());
        stores.gameActiveEvents().deleteByGameId(payload.gameId());
        stores.gameChains().deleteByGameId(payload.gameId());
        stores.terminalResults().saveEndReasonAndScores(payload.gameId(), payload.endReason(), finalScores);
        for (var finalScore : finalScores) {
            stores.gamePlayers()
                    .findByGameIdAndPlayerId(payload.gameId(), finalScore.playerId())
                    .ifPresent(existingPlayer ->
                            stores.gamePlayers().save(payload.gameId(), existingPlayer.withScore(finalScore.score())));
        }
    }

    void applyFactionRevealed(FactionRevealedPayload payload) {
        for (var reveal : payload.reveals()) {
            stores.gamePlayers()
                    .findByGameIdAndPlayerId(payload.gameId(), reveal.playerId())
                    .ifPresent(existing -> stores.gamePlayers()
                            .save(
                                    payload.gameId(),
                                    existing.withFaction(reveal.faction().name())));
        }
    }

    void applyResolutionStarted(ResolutionStartedPayload payload) {
        var existing = lockGame(payload.gameId());
        if (isSupersededOrGameEnded(payload.eraNumber(), existing)
                || regressesPhaseWithinEra(existing, payload.eraNumber(), Phase.RESOLUTION)) {
            log.warn(
                    "ResolutionStarted for past/ended/already-resolved era {} in game {} — skipping",
                    payload.eraNumber(),
                    payload.gameId());
            return;
        }
        stores.gameProjections()
                .save(new GameProjection(
                        payload.gameId(),
                        payload.eraNumber(),
                        Phase.RESOLUTION,
                        existing.pendingParadoxIds(),
                        existing.lastRoundSummary(),
                        null,
                        null,
                        null,
                        existing.revision(),
                        existing.lastUpdatedAt(),
                        List.of(),
                        existing.cascadedEventIds(),
                        existing.actionMode()));
    }

    // Keeps only the newest round per player, ordered by era then round: a late delivery of an earlier round
    // must not replace a later one. Keyed by game and player alone, so it needs no existing player state and
    // does not depend on arriving after GameStarted or ActionRoundStarted.
    void applySpecialActionAvailabilityReported(SpecialActionAvailabilityReportedPayload payload) {
        var report = new SpecialAvailabilityReport(
                payload.gameId(),
                payload.playerId(),
                payload.eraNumber(),
                payload.roundNumber(),
                payload.specials().stream()
                        .map(special -> new SpecialAvailability(
                                special.specialAction().name(),
                                special.available(),
                                special.unavailableReason() == null
                                        ? null
                                        : special.unavailableReason().name(),
                                special.foresightModes() == null
                                        ? null
                                        : special.foresightModes().stream()
                                                .map(Enum::name)
                                                .toList()))
                        .toList());
        var stored = stores.specialAvailabilities().findByGameIdAndPlayerId(payload.gameId(), payload.playerId());
        if (stored.isPresent() && report.isOlderThan(stored.get())) {
            log.warn(
                    "SpecialActionAvailabilityReported for past era {} round {} in game {} — skipping",
                    payload.eraNumber(),
                    payload.roundNumber(),
                    payload.gameId());
            return;
        }
        stores.specialAvailabilities().save(report);
    }

    void applyRoundMode(RoundActionModeSelectedPayload payload) {
        var game = lockGame(payload.gameId());
        if (game.phase() == Phase.GAME_ENDED) {
            return;
        }
        var pinned =
                game.pinActionMode(RoundActionMode.valueOf(payload.actionMode().name()));
        if (!game.equals(pinned)) {
            stores.gameProjections().save(pinned);
        }
    }

    void applyRoundReady(RoundParticipantReadyPayload payload) {
        var game = lockGame(payload.gameId());
        if (isSupersededOrGameEnded(payload.eraNumber(), game)) {
            return;
        }
        var state = roundReadiness(payload.gameId());
        saveRoundReadiness(state, state.ready(payload.eraNumber(), payload.roundNumber(), payload.playerId()));
    }

    void applyRoundClosed(ActionRoundClosedPayload payload) {
        var game = lockGame(payload.gameId());
        if (isSupersededOrGameEnded(payload.eraNumber(), game)) {
            return;
        }
        var state = roundReadiness(payload.gameId());
        if (game.actionMode() != RoundActionMode.SINGLE_SLOT) {
            saveRoundReadiness(state, state.close(payload.eraNumber(), payload.roundNumber()));
        }
    }

    void applyActorRoundPlan(RoundPlan plan) {
        var game = lockGame(plan.gameId());
        if (isSupersededOrGameEnded(plan.eraNumber(), game)) {
            return;
        }
        // A receipt can precede its public opening or readiness. Its coordinate is immutable.
        if (stores.roundPlans().savePlanIfAbsent(plan)) {
            if (plan.card() != null) {
                stores.playerGameStates()
                        .findByGameIdAndPlayerId(plan.gameId(), plan.playerId())
                        .ifPresent(state -> stores.playerGameStates()
                                .save(state.withoutCard(plan.card().cardInstanceId())));
            }
            stores.gameProjections().save(game);
        }
    }

    private void trimRoundFacts(UUID gameId, int eraNumber) {
        stores.roundPlans().findReadiness(gameId).ifPresent(state -> {
            var trimmed = state.forgetThroughEra(eraNumber);
            if (trimmed.rounds().isEmpty()) {
                stores.roundPlans().deleteReadiness(gameId);
            } else if (!state.equals(trimmed)) {
                stores.roundPlans().saveReadiness(trimmed);
            }
        });
    }

    private RoundReadiness roundReadiness(UUID gameId) {
        return stores.roundPlans().findReadiness(gameId).orElseGet(() -> new RoundReadiness(gameId));
    }

    private void saveRoundReadiness(RoundReadiness before, RoundReadiness after) {
        if (!before.equals(after)) {
            stores.roundPlans().saveReadiness(after);
            touchRevision(after.gameId());
        }
    }

    void applyActionRoundStarted(ActionRoundStartedPayload payload, Instant occurredAt) {
        var phase = switch (payload.roundNumber()) {
            case 1 -> Phase.ACTION_ROUND_1;
            case 2 -> Phase.ACTION_ROUND_2;
            case 3 -> Phase.ACTION_ROUND_3;
            default -> throw new IllegalArgumentException("Unsupported roundNumber " + payload.roundNumber());
        };
        var existing = lockGame(payload.gameId());
        if (isSupersededOrGameEnded(payload.eraNumber(), existing)
                || regressesPhaseWithinEra(existing, payload.eraNumber(), phase)) {
            log.warn(
                    "ActionRoundStarted for past/ended/already-passed era {} in game {} — skipping",
                    payload.eraNumber(),
                    payload.gameId());
            return;
        }
        // The round timer is an authoritative owner fact: expiry is opening time plus allotted seconds.
        var expiresAt = occurredAt == null ? null : occurredAt.plusSeconds(payload.timerSeconds());
        if (payload.roundNumber() == 1) {
            stores.declarationWindows().deleteByGameIdAndEraNumber(payload.gameId(), payload.eraNumber());
            stores.declarationOffers().deleteByGameIdAndEraNumber(payload.gameId(), payload.eraNumber());
        }
        stores.gameProjections()
                .save(new GameProjection(
                        payload.gameId(),
                        payload.eraNumber(),
                        phase,
                        existing.pendingParadoxIds(),
                        existing.lastRoundSummary(),
                        payload.roundNumber(),
                        expiresAt,
                        null,
                        existing.revision(),
                        existing.lastUpdatedAt(),
                        List.of(),
                        existing.cascadedEventIds(),
                        existing.actionMode()));
    }

    void applyDeclarationWindowOpened(DeclarationWindowOpenedPayload payload) {
        var existing = lockGame(payload.gameId());
        if (isDeclarationFactStale(payload.gameId(), payload.eraNumber(), existing)) {
            log.warn(
                    "DeclarationWindowOpened for stale or closed era {} in game {} — skipping",
                    payload.eraNumber(),
                    payload.gameId());
            return;
        }
        stores.declarationWindows()
                .saveIfAbsent(new DeclarationWindow(payload.gameId(), payload.eraNumber(), payload.expiresAt()));
        touchRevision(payload.gameId());
    }

    void applyDeclarationOptionsOffered(DeclarationOptionsOfferedPayload payload) {
        var existing = lockGame(payload.gameId());
        if (isDeclarationFactStale(payload.gameId(), payload.eraNumber(), existing)) {
            log.warn(
                    "DeclarationOptionsOffered for stale or closed era {} in game {} — skipping",
                    payload.eraNumber(),
                    payload.gameId());
            return;
        }
        if (stores.declarationOffers()
                .findByGameIdAndPlayerIdAndEraNumber(payload.gameId(), payload.playerId(), payload.eraNumber())
                .isPresent()) {
            return;
        }
        stores.declarationOffers()
                .saveIfAbsent(new DeclarationOffer(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        payload.eligibleModes().stream()
                                .map(mode -> DeclarationOffer.Mode.valueOf(mode.name()))
                                .toList()));
        touchRevision(payload.gameId());
    }

    void applyCardPlayed(CardPlayedPayload payload) {
        // The submission is the player's own accepted decision: it is recorded even when the
        // player-state row does not exist yet (out-of-order delivery), while hand removal still
        // needs the row. The era guard keeps a delayed card from resurrecting a submission that
        // EraEnded or GameEnded already cleared; the query only exposes the current era either way.
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "CardPlayed")) {
            return;
        }
        var targets = new PlayerSubmission.Targets(
                payload.targetEventId(),
                payload.targetEventIds(),
                payload.targetOutcomeId(),
                null,
                payload.sourceOutcomeId(),
                payload.targetPlayerId(),
                payload.targetPlayerIds());
        stores.playerSubmissions()
                .upsert(new PlayerSubmission(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        payload.roundNumber(),
                        PlayerSubmission.SubmissionWindow.ACTION,
                        PlayerSubmission.SubmissionChoice.CARD,
                        new PlayerSubmission.SubmittedCard(
                                payload.cardInstanceId(),
                                payload.cardType().name(),
                                payload.grade().name(),
                                payload.disguiseCategory() == null
                                        ? null
                                        : payload.disguiseCategory().name()),
                        null,
                        targets.isEmpty() ? null : targets));
        touchRevision(payload.gameId());
        stores.playerGameStates()
                .findByGameIdAndPlayerId(payload.gameId(), payload.playerId())
                .ifPresentOrElse(
                        existing -> stores.playerGameStates().save(existing.withoutCard(payload.cardInstanceId())),
                        () -> log.warn(
                                "CardPlayed for unknown player {} in game {} — skipping hand removal",
                                payload.playerId(),
                                payload.gameId()));
    }

    void applySpecialActionPlayed(SpecialActionPlayedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "SpecialActionPlayed")) {
            return;
        }
        stores.playerSubmissions()
                .upsert(new PlayerSubmission(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        payload.roundNumber(),
                        PlayerSubmission.SubmissionWindow.ACTION,
                        PlayerSubmission.SubmissionChoice.SPECIAL,
                        null,
                        payload.specialAction().name(),
                        specialTargets(payload)));
        touchRevision(payload.gameId());
    }

    private static PlayerSubmission.Targets specialTargets(SpecialActionPlayedPayload payload) {
        var targets = new PlayerSubmission.Targets(
                payload.targetEventId(),
                null,
                payload.targetOutcomeId(),
                payload.sourceEventId(),
                payload.sourceOutcomeId(),
                payload.targetPlayerId(),
                null);
        return targets.isEmpty() ? null : targets;
    }

    void applyActionRoundPassed(ActionRoundPassedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "ActionRoundPassed")) {
            return;
        }
        stores.playerSubmissions()
                .upsert(new PlayerSubmission(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        payload.roundNumber(),
                        PlayerSubmission.SubmissionWindow.ACTION,
                        PlayerSubmission.SubmissionChoice.PASS,
                        null,
                        null,
                        null));
        touchRevision(payload.gameId());
    }

    void applyParadoxResolutionCardPlayed(ParadoxResolutionCardPlayedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "ParadoxResolutionCardPlayed")) {
            return;
        }
        var targets = new PlayerSubmission.Targets(
                payload.targetEventId(), null, payload.targetOutcomeId(), null, null, null, null);
        stores.playerSubmissions()
                .upsert(new PlayerSubmission(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        null,
                        PlayerSubmission.SubmissionWindow.PARADOX_RESOLUTION,
                        PlayerSubmission.SubmissionChoice.CARD,
                        new PlayerSubmission.SubmittedCard(
                                payload.cardInstanceId(),
                                payload.cardType().name(),
                                payload.grade().name(),
                                null),
                        null,
                        targets.isEmpty() ? null : targets));
        touchRevision(payload.gameId());
    }

    void applyParadoxResolutionPassed(ParadoxResolutionPassedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "ParadoxResolutionPassed")) {
            return;
        }
        stores.playerSubmissions()
                .upsert(new PlayerSubmission(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        null,
                        PlayerSubmission.SubmissionWindow.PARADOX_RESOLUTION,
                        PlayerSubmission.SubmissionChoice.PASS,
                        null,
                        null,
                        null));
        touchRevision(payload.gameId());
    }

    void applyParadoxResolutionCardsOffered(ParadoxResolutionCardsOfferedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "ParadoxResolutionCardsOffered")) {
            return;
        }
        stores.resolutionCardOffers()
                .upsert(new ResolutionCardOffer(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        payload.cards().stream()
                                .map(card -> new ResolutionCardOffer.Card(
                                        card.cardInstanceId(),
                                        card.cardType().name(),
                                        card.grade().name()))
                                .toList()));
        touchRevision(payload.gameId());
    }

    void applyRoundSummaryPublished(RoundSummaryPublishedPayload payload) {
        var existing = lockGame(payload.gameId());
        if (isSupersededOrGameEnded(payload.eraNumber(), existing)) {
            log.warn(
                    "RoundSummaryPublished for stale or ended era {} round {} in game {} — skipping",
                    payload.eraNumber(),
                    payload.roundNumber(),
                    payload.gameId());
            return;
        }
        var readiness = roundReadiness(payload.gameId());
        var closed = existing.actionMode() == RoundActionMode.SINGLE_SLOT
                ? readiness
                : readiness.close(payload.eraNumber(), payload.roundNumber());
        if (isStaleRoundSummary(payload, existing.lastRoundSummary())) {
            saveRoundReadiness(readiness, closed);
            return;
        }
        if (!closed.equals(readiness)) {
            stores.roundPlans().saveReadiness(closed);
        }
        var summary = new LastRoundSummary(
                payload.eraNumber(),
                payload.roundNumber(),
                payload.actionSummaries().stream()
                        .map(action -> new RoundActionSummary(
                                action.playerId(),
                                action.actionCategory() == null
                                        ? null
                                        : action.actionCategory().name(),
                                action.actionFamily() == null
                                        ? null
                                        : action.actionFamily().name(),
                                action.skipped()))
                        .toList());
        stores.gameProjections()
                .save(new GameProjection(
                        existing.gameId(),
                        existing.eraNumber(),
                        existing.phase(),
                        existing.pendingParadoxIds(),
                        summary,
                        existing.currentRoundNumber(),
                        existing.actionRoundExpiresAt(),
                        existing.paradoxResolutionExpiresAt(),
                        existing.revision(),
                        existing.lastUpdatedAt(),
                        existing.affectedEventIds(),
                        existing.cascadedEventIds(),
                        existing.actionMode()));
    }

    void applyScoresUpdated(ScoresUpdatedPayload payload) {
        if (lockGame(payload.gameId()).phase() == Phase.GAME_ENDED) {
            return;
        }
        for (var update : payload.updates()) {
            stores.gamePlayers()
                    .findByGameIdAndPlayerId(payload.gameId(), update.playerId())
                    .ifPresent(existing ->
                            stores.gamePlayers().save(payload.gameId(), existing.withScore(update.newTotal())));
        }
    }

    // Public per-seat state like the score: every listed seat takes that era's cumulative value, which an older era's
    // fact never replaces. Find-or-create because the roster row may not exist yet under out-of-order delivery.
    void applyEraStandingsUpdated(EraStandingsUpdatedPayload payload) {
        var projection = lockGame(payload.gameId());
        if (projection.phase() == Phase.GAME_ENDED) {
            return;
        }
        var event = EraStandingsEvent.from(payload);
        var changed = false;
        for (var seat : event.seats()) {
            var player = findOrCreateGamePlayer(event.gameId(), seat.standing().playerId());
            var updated = player.withMatchPoints(event.eraNumber(), seat.cumulativePoints());
            if (updated != player) {
                stores.gamePlayers().save(event.gameId(), updated);
                changed = true;
            } else if (player.matchPointsEra() == event.eraNumber()
                    && !player.matchPoints().equals(seat.cumulativePoints())) {
                log.warn(
                        "Conflicting cumulative standings for game {} era {} player {}",
                        event.gameId(),
                        event.eraNumber(),
                        player.playerId());
            }
        }
        if (changed) {
            stores.gameProjections().save(projection);
        }
    }

    // Only a blocked Annihilate tells the player anything new; the record is caller-scoped and attached to their own
    // submission when the state is read, so either arrival order of the two facts gives the same view.
    void applyAnnihilationResolved(AnnihilationResolvedPayload payload) {
        if (!Boolean.TRUE.equals(payload.blockedByChainProtection())
                || isStaleEra(payload.gameId(), payload.eraNumber(), "AnnihilationResolved")) {
            return;
        }
        stores.blockedAnnihilations()
                .saveIfAbsent(new BlockedAnnihilation(
                        payload.gameId(), payload.annihilatingPlayerId(), payload.eraNumber(), payload.roundNumber()));
        touchRevision(payload.gameId());
    }

    void applyOutcomeApplied(OutcomeAppliedPayload payload) {
        lockGame(payload.gameId());
        stores.gameActiveEvents().markResolved(payload.gameId(), payload.eventId());
        stores.gameActiveEvents().deleteByGameIdAndEventId(payload.gameId(), payload.eventId());
    }

    void applyProbabilityStateRevealed(ProbabilityStateRevealedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "ProbabilityStateRevealed")) {
            return;
        }
        stores.revealedProbabilityIntel()
                .upsertLatest(new RevealedProbabilityIntel(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        payload.eventId(),
                        payload.roundNumber(),
                        payload.outcomes().stream()
                                .map(outcome -> new RevealedProbabilityOutcome(
                                        outcome.outcomeId(),
                                        outcome.probability(),
                                        outcome.isAnnihilated(),
                                        outcome.isSealed()))
                                .toList()));
    }

    private boolean isStaleEra(UUID gameId, int eraNumber, String eventType) {
        var known = lockGame(gameId);
        if (isSupersededOrGameEnded(eraNumber, known)) {
            log.warn("{} for past/ended era {} in game {} — skipping", eventType, eraNumber, gameId);
            return true;
        }
        return false;
    }

    private boolean isDeclarationFactStale(UUID gameId, int eraNumber, GameProjection projection) {
        if (isSupersededOrGameEnded(eraNumber, projection)
                || (eraNumber == projection.eraNumber() && projection.phase() != Phase.ERA_START)) {
            log.warn("Declaration fact for stale or closed era {} in game {} — skipping", eraNumber, gameId);
            return true;
        }
        return false;
    }

    /**
     * Advances the per-game freshness marker for writes that do not move the phase themselves
     * (bands, declarations, expose facts, submissions, winners) — re-saving the locked projection
     * changes no coordinates and only bumps {@code revision}/{@code lastUpdatedAt} in the adapter.
     */
    private void updateBoard(UUID gameId, Consumer<ObjectiveBoard> change) {
        var game = lockGame(gameId);
        var before = stores.gameProjections().objectives(gameId).orElseGet(ObjectiveBoard::new);
        var board = before.copy();
        change.accept(board);
        if (!board.equals(before)) {
            stores.gameProjections().saveObjectives(gameId, board);
            stores.gameProjections().save(game);
        }
    }

    void applyEraOpeningPublished(EraOpeningPublishedPayload payload) {
        var events = payload.events().stream()
                .map(event -> new ObjectiveBoard.Opening(
                        event.eventId(),
                        event.outcomes().stream()
                                .map(outcome -> new ObjectiveBoard.Outcome(
                                        outcome.outcomeId(), outcome.weight(), outcome.eligible()))
                                .toList()))
                .toList();
        updateBoard(payload.gameId(), board -> board.openings().putIfAbsent(payload.eraNumber(), events));
    }

    void applyObjectiveMarksBanked(ObjectiveMarksBankedPayload payload) {
        var marks = payload.marks().stream()
                .map(mark -> new ObjectiveBoard.Mark(mark.playerId(), mark.delta(), mark.total()))
                .toList();
        updateBoard(payload.gameId(), board -> board.banks().putIfAbsent(payload.eraNumber(), marks));
    }

    private ParadoxClosures closures(UUID gameId) {
        return stores.gameProjections().paradoxClosures(gameId).orElseGet(ParadoxClosures::new);
    }

    void applyEraResolutionCompleted(EraResolutionCompletedPayload payload) {
        var existing = lockGame(payload.gameId());
        if (!isSupersededOrGameEnded(payload.eraNumber(), existing)) {
            var closed = closures(payload.gameId()).complete(payload.eraNumber());
            stores.gameProjections().saveParadoxClosures(payload.gameId(), closed);
            advanceToResolution(existing, payload.eraNumber());
        }
        if (payload.objectiveEvaluations() == null) {
            return;
        }
        var evaluations = payload.objectiveEvaluations().stream()
                .map(value -> new ObjectiveBoard.Evaluation(
                        payload.eraNumber(),
                        value.playerId(),
                        value.eventId(),
                        value.targetOutcomeId(),
                        value.qualified(),
                        value.reason().name()))
                .toList();
        updateBoard(payload.gameId(), board -> board.evaluations().putIfAbsent(payload.eraNumber(), evaluations));
    }

    void applyForesightReservationChanged(ForesightReservationChangedPayload payload) {
        updateBoard(
                payload.gameId(),
                board -> board.reserve(new ObjectiveBoard.Reservation(
                        payload.playerId(),
                        payload.eraNumber(),
                        payload.reservedEra(),
                        payload.catalogEventId(),
                        payload.outcomeIndex(),
                        payload.status().name(),
                        payload.boundEventId(),
                        payload.boundOutcomeId())));
    }

    void applyForesightWritingStateChanged(ForesightWritingStateChangedPayload payload) {
        updateBoard(
                payload.gameId(),
                board -> board.write(
                        payload.eraNumber(),
                        new ObjectiveBoard.Writing(
                                payload.playerId(),
                                new ObjectiveBoard.Target(payload.eventId(), payload.outcomeId()),
                                "ACTIVE".equals(payload.state().name()))));
    }

    void applyWeaverConnectionStatePublished(WeaverConnectionStatePublishedPayload payload, Long offset) {
        var link = payload.pendingLink();
        var pending = link == null ? null : new ObjectiveBoard.Target(link.eventId(), link.outcomeId());
        updateBoard(
                payload.gameId(),
                board -> board.connect(
                        payload.eraNumber(),
                        new ObjectiveBoard.Connection(
                                payload.playerId(),
                                links(payload.confirmedHistory()),
                                links(payload.activeLinks()),
                                payload.successorThemes().stream()
                                        .map(Enum::name)
                                        .toList(),
                                List.copyOf(payload.openingMatchingEventIds()),
                                pending),
                        offset,
                        payload.connectionRevision()));
    }

    private static List<ObjectiveBoard.Link> links(List<ConfirmedConnection> values) {
        return values.stream()
                .map(value -> new ObjectiveBoard.Link(value.eventId(), value.outcomeId(), value.eraNumber()))
                .toList();
    }

    private void touchRevision(UUID gameId) {
        stores.gameProjections().save(lockGame(gameId));
    }

    void applyInfluenceTraced(InfluenceTracedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "InfluenceTraced")) {
            return;
        }
        stores.revealedInfluenceIntel()
                .upsertLatest(new RevealedInfluenceIntel(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        payload.targetEventId(),
                        payload.roundNumber(),
                        payload.influencerPlayerIds() == null ? List.of() : payload.influencerPlayerIds(),
                        payload.mimicInfluencerPlayerIds() == null ? List.of() : payload.mimicInfluencerPlayerIds()));
    }

    // Intercept is observe-only: the target's hand is never mutated here — only CardPlayed
    // removes cards. The intel identity's eventId carries the observed target player.
    void applyHandCardIntercepted(HandCardInterceptedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "HandCardIntercepted")) {
            return;
        }
        var cards = payload.revealedCards() == null
                ? List.<RevealedHandCard>of()
                : payload.revealedCards().stream()
                        .map(card -> new RevealedHandCard(
                                card.cardInstanceId(),
                                card.cardType().name(),
                                card.grade().name()))
                        .toList();
        stores.revealedHandCardIntel()
                .upsertLatest(new RevealedHandCardIntel(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        payload.targetPlayerId(),
                        payload.roundNumber(),
                        cards));
    }

    void applyForesightRevealed(ForesightRevealedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "ForesightRevealed")) {
            return;
        }
        stores.foresightPreviews()
                .upsert(new ForesightPreview(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        payload.nextEraNumber(),
                        payload.revealedEvents().stream()
                                .map(event -> new ForesightPreviewEvent(
                                        event.catalogEventId(),
                                        event.title(),
                                        event.outcomes().stream()
                                                .map(outcome -> new ForesightPreviewOutcome(
                                                        outcome.catalogOutcomeId(),
                                                        outcome.description(),
                                                        outcome.initialProbability()))
                                                .toList()))
                                .toList(),
                        payload.emptyReason()));
    }

    // The timeline publication carries no round: it fires once per era after the Round 2
    // resolution replay, so bands are stored with observedInRound 2 rather than inventing a
    // round from consumption order. Each publication replaces the era's bands wholesale.
    private static final int BAND_OBSERVED_IN_ROUND = 2;

    void applyAdjustedBandsPublished(AdjustedBandsPublishedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "AdjustedBandsPublished")) {
            return;
        }
        stores.publicBands()
                .replaceAll(
                        payload.gameId(),
                        payload.eraNumber(),
                        payload.eventStates().stream()
                                .map(event -> new PublicBand(
                                        payload.gameId(),
                                        payload.eraNumber(),
                                        event.eventId(),
                                        BAND_OBSERVED_IN_ROUND,
                                        event.outcomes().stream()
                                                .map(outcome -> new PublicBand.OutcomeBand(
                                                        outcome.outcomeId(),
                                                        outcome.band().name()))
                                                .toList()))
                                .toList());
        touchRevision(payload.gameId());
    }

    void applyActivistDeclarationRecorded(ActivistDeclarationRecordedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "ActivistDeclarationRecorded")) {
            return;
        }
        stores.publicDeclarations()
                .upsert(new PublicDeclaration(
                        payload.gameId(),
                        payload.eraNumber(),
                        payload.playerId(),
                        payload.mode().name(),
                        payload.targetEventId(),
                        payload.targetOutcomeId(),
                        payload.openingWeight(),
                        payload.qualifyingWeight()));
        stores.playerSubmissions()
                .upsert(new PlayerSubmission(
                        payload.gameId(),
                        payload.playerId(),
                        payload.eraNumber(),
                        null,
                        PlayerSubmission.SubmissionWindow.DECLARATION,
                        null,
                        null,
                        null,
                        null));
        touchRevision(payload.gameId());
    }

    void applyExposeSignatureRevealed(ExposeSignatureRevealedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "ExposeSignatureRevealed")) {
            return;
        }
        var signature = payload.signature();
        stores.exposeFacts()
                .upsert(new ExposeFact(
                        payload.gameId(),
                        payload.eraNumber(),
                        payload.activistPlayerId(),
                        payload.targetPlayerId(),
                        payload.roundNumber(),
                        signature.type().name(),
                        signature.targetEventId(),
                        signature.sourceOutcomeId(),
                        signature.targetOutcomeId(),
                        false));
        touchRevision(payload.gameId());
    }

    void applyExposeBehaviorChanged(ExposeBehaviorChangedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "ExposeBehaviorChanged")) {
            return;
        }
        stores.exposeFacts()
                .upsert(new ExposeFact(
                        payload.gameId(),
                        payload.eraNumber(),
                        payload.activistPlayerId(),
                        payload.targetPlayerId(),
                        payload.roundNumber(),
                        null,
                        null,
                        null,
                        null,
                        true));
        touchRevision(payload.gameId());
    }

    void applyWinConditionMet(WinConditionMetPayload payload) {
        stores.terminalResults()
                .addWinners(
                        payload.gameId(),
                        List.of(new TerminalResult.TerminalWinner(
                                payload.winnerId(),
                                payload.faction().name(),
                                payload.winType(),
                                resolveWinConditions(payload).orElse(null))));
        touchRevision(payload.gameId());
    }

    /** Empty when the winner met no normal-victory condition (last-player-standing and special endings). */
    private static Optional<List<String>> resolveWinConditions(WinConditionMetPayload payload) {
        if (payload.winConditions() != null && !payload.winConditions().isEmpty()) {
            var conditions = payload.winConditions().stream()
                    .filter(condition -> condition != WinCondition.UNKNOWN)
                    .map(Enum::name)
                    .toList();
            if (!conditions.isEmpty()) {
                return Optional.of(conditions);
            }
        }
        if ("SCORE_THRESHOLD".equals(payload.winType()) || "FACTION_OBJECTIVE".equals(payload.winType())) {
            return Optional.of(List.of(payload.winType()));
        }
        return Optional.empty();
    }

    void applyTimelineCollapsed(TimelineCollapsedPayload payload) {
        if (isStaleEra(payload.gameId(), payload.eraNumber(), "TimelineCollapsed")) {
            return;
        }
        stores.terminalResults()
                .addWinners(
                        payload.gameId(),
                        payload.winners().stream()
                                .map(winner -> new TerminalResult.TerminalWinner(
                                        winner.playerId(), winner.faction().name()))
                                .toList());
        touchRevision(payload.gameId());
    }

    void applyTimelineStabilized(TimelineStabilizedPayload payload) {
        stores.terminalResults()
                .addWinners(
                        payload.gameId(),
                        payload.winners().stream()
                                .map(winner -> new TerminalResult.TerminalWinner(
                                        winner.playerId(), winner.faction().name()))
                                .toList());
        touchRevision(payload.gameId());
    }

    // New chainId always replaces the tracked chain (a new chain has started); a message for the tracked
    // chainId
    // is rejected once that chain is terminal, and ChainLinkAdded is additionally rejected when its
    // chainLength does not exceed the tracked length — guards a message with no eraNumber to key staleness on.
    void applyChainLinkAdded(ChainLinkAddedPayload payload) {
        var game = lockGame(payload.gameId());
        if (game.phase() == Phase.GAME_ENDED) {
            log.warn("ChainLinkAdded for ended game {} — skipping", payload.gameId());
            return;
        }
        var existing = stores.gameChains().findByGameId(payload.gameId());
        if (applySnapshot(
                game,
                payload.chainId(),
                payload.chainState(),
                existing,
                null,
                state -> state.length() == payload.chainLength()
                        && state.length() > 0
                        && state.confirmedEventIds().getLast().equals(payload.linkedEventId())
                        && state.status() != PublicChainStatus.BROKEN
                        && state.pendingLink() == null)) {
            return;
        }
        if (isStaleChainMessage(existing, payload.chainId())) {
            log.warn("ChainLinkAdded for resolved chain {} in game {} — skipping", payload.chainId(), payload.gameId());
            return;
        }
        if (isSameChain(existing, payload.chainId())
                && payload.chainLength() <= existing.get().length()) {
            log.warn(
                    "ChainLinkAdded stale length {} for chain {} in game {} — skipping",
                    payload.chainLength(),
                    payload.chainId(),
                    payload.gameId());
            return;
        }
        // The pending link just confirmed into the chain, so it clears; its event joins the confirmed
        // link events unless a redelivery already recorded it.
        var confirmed = existing.isPresent() && isSameChain(existing, payload.chainId())
                ? confirmedPlus(existing.get().confirmedEventIds(), payload.linkedEventId())
                : List.of(payload.linkedEventId());
        stores.gameChains()
                .save(
                        payload.gameId(),
                        new GameChain(
                                payload.gameId(),
                                payload.chainId(),
                                ChainStatus.ACTIVE,
                                payload.chainLength(),
                                confirmed));
    }

    void applyChainCompleted(ChainCompletedPayload payload) {
        var game = lockGame(payload.gameId());
        if (game.phase() == Phase.GAME_ENDED) {
            log.warn("ChainCompleted for ended game {} — skipping", payload.gameId());
            return;
        }
        var existing = stores.gameChains().findByGameId(payload.gameId());
        if (applySnapshot(
                game,
                payload.chainId(),
                payload.chainState(),
                existing,
                null,
                state -> state.status() == PublicChainStatus.COMPLETED
                        && state.confirmedEventIds()
                                .equals(payload.links().stream()
                                        .map(ChainCompletedChainLink::eventId)
                                        .toList()))) {
            return;
        }
        if (isStaleChainMessage(existing, payload.chainId())) {
            log.warn("ChainCompleted for resolved chain {} in game {} — skipping", payload.chainId(), payload.gameId());
            return;
        }
        stores.gameChains()
                .save(
                        payload.gameId(),
                        new GameChain(
                                payload.gameId(),
                                payload.chainId(),
                                ChainStatus.COMPLETED,
                                payload.links().size(),
                                payload.links().stream()
                                        .map(ChainCompletedChainLink::eventId)
                                        .toList()));
    }

    // REWEAVE only moves the pending link, so a live chainLength always equals the tracked value rather than
    // exceeding it — the growth-only staleness guard applyChainLinkAdded uses does not apply here; re-saving the
    // same (chainId, ACTIVE, chainLength) shape on redelivery is already idempotent. A re-anchor never changes
    // confirmed length by construction, so a payload naming a different length for the tracked ACTIVE chain is
    // necessarily stale (for instance a dead-letter replay from before the chain grew): it must neither regress
    // the length, nor truncate the confirmed link events, nor overwrite a newer pending link. Confirmed link
    // events stay exactly the tracked ones, truncated to the payload length.
    void applyChainReAnchored(ChainReAnchoredPayload payload) {
        var game = lockGame(payload.gameId());
        if (game.phase() == Phase.GAME_ENDED) {
            log.warn("ChainReAnchored for ended game {} — skipping", payload.gameId());
            return;
        }
        var existing = stores.gameChains().findByGameId(payload.gameId());
        if (applySnapshot(
                game,
                payload.chainId(),
                payload.chainState(),
                existing,
                payload.eraNumber(),
                state -> state.length() == payload.chainLength()
                        && new OutcomeTarget(payload.linkedEventId(), payload.linkedOutcomeId())
                                .equals(state.pendingLink()))) {
            return;
        }
        if (isSupersededOrGameEnded(payload.eraNumber(), game)) {
            return;
        }
        if (isStaleChainMessage(existing, payload.chainId())) {
            log.warn(
                    "ChainReAnchored for resolved chain {} in game {} — skipping", payload.chainId(), payload.gameId());
            return;
        }
        if (isSameChain(existing, payload.chainId())
                && payload.chainLength() != existing.get().length()) {
            log.warn(
                    "ChainReAnchored length {} does not match tracked length {} for chain {} in game {} — skipping",
                    payload.chainLength(),
                    existing.get().length(),
                    payload.chainId(),
                    payload.gameId());
            return;
        }
        var confirmed = existing.isPresent() && isSameChain(existing, payload.chainId())
                ? confirmedKept(existing.get().confirmedEventIds(), payload.chainLength())
                : List.<UUID>of();
        stores.gameChains()
                .save(
                        payload.gameId(),
                        new GameChain(
                                payload.gameId(),
                                payload.chainId(),
                                ChainStatus.ACTIVE,
                                payload.chainLength(),
                                new GameChain.PendingLink(
                                        payload.linkedEventId(), payload.linkedOutcomeId(), payload.eraNumber()),
                                confirmed));
    }

    // The pending link is a public fact, but the projection shows a chain only from its first confirmed link, so a
    // Thread for a game with no tracked chain, another chain, or a resolved chain changes nothing. Redelivery stores
    // the same link.
    // A Thread of an earlier era than the game's current one is a record replayed late (for instance from the
    // dead-letter topic). Restore revisioned history but never reopen a settled pending target.
    void applyChainLinkThreaded(ChainLinkThreadedPayload payload) {
        var game = lockGame(payload.gameId());
        if (game.phase() == Phase.GAME_ENDED) {
            log.warn("ChainLinkThreaded for ended game {} — skipping", payload.gameId());
            return;
        }
        if (payload.chainState() == null && isSupersededOrGameEnded(payload.eraNumber(), game)) {
            log.warn("ChainLinkThreaded for past era {} in game {} — skipping", payload.eraNumber(), payload.gameId());
            return;
        }
        var existing = stores.gameChains().findByGameId(payload.gameId());
        if (applySnapshot(
                game,
                payload.chainId(),
                payload.chainState(),
                existing,
                payload.eraNumber(),
                state -> new OutcomeTarget(payload.eventId(), payload.outcomeId()).equals(state.pendingLink()))) {
            return;
        }
        if (!isSameChain(existing, payload.chainId()) || isStaleChainMessage(existing, payload.chainId())) {
            return;
        }
        stores.gameChains()
                .save(
                        payload.gameId(),
                        existing.get()
                                .withPendingLink(new GameChain.PendingLink(
                                        payload.eventId(), payload.outcomeId(), payload.eraNumber())));
    }

    // The link cleared without confirming: length, status and confirmed link events stay as they are. It
    // clears only the link it names, so a late invalidation of an earlier link never removes the pending
    // link a later Thread set.
    void applyChainLinkInvalidated(ChainLinkInvalidatedPayload payload) {
        var game = lockGame(payload.gameId());
        if (game.phase() == Phase.GAME_ENDED) {
            log.warn("ChainLinkInvalidated for ended game {} — skipping", payload.gameId());
            return;
        }
        var existing = stores.gameChains().findByGameId(payload.gameId());
        if (applySnapshot(
                game,
                payload.chainId(),
                payload.chainState(),
                existing,
                null,
                state -> state.status() == PublicChainStatus.ACTIVE
                        && state.length() == payload.chainLength()
                        && state.pendingLink() == null)) {
            return;
        }
        if (!isSameChain(existing, payload.chainId())
                || isStaleChainMessage(existing, payload.chainId())
                || !namesPendingLink(existing.get(), payload)) {
            return;
        }
        var tracked = existing.get();
        stores.gameChains()
                .save(
                        payload.gameId(),
                        new GameChain(
                                payload.gameId(),
                                payload.chainId(),
                                tracked.status(),
                                tracked.length(),
                                null,
                                confirmedKept(tracked.confirmedEventIds(), payload.chainLength())));
    }

    void applyChainBroken(ChainBrokenPayload payload) {
        var game = lockGame(payload.gameId());
        if (game.phase() == Phase.GAME_ENDED) {
            log.warn("ChainBroken for ended game {} — skipping", payload.gameId());
            return;
        }
        var existing = stores.gameChains().findByGameId(payload.gameId());
        if (applySnapshot(
                game,
                payload.chainId(),
                payload.chainState(),
                existing,
                null,
                state ->
                        state.status() == PublicChainStatus.BROKEN && state.length() == payload.chainLengthAtBreak())) {
            return;
        }
        if (isStaleChainMessage(existing, payload.chainId())) {
            log.warn("ChainBroken for resolved chain {} in game {} — skipping", payload.chainId(), payload.gameId());
            return;
        }
        var confirmed = existing.isPresent() && isSameChain(existing, payload.chainId())
                ? confirmedKept(existing.get().confirmedEventIds(), payload.chainLengthAtBreak())
                : List.<UUID>of();
        stores.gameChains()
                .save(
                        payload.gameId(),
                        new GameChain(
                                payload.gameId(),
                                payload.chainId(),
                                ChainStatus.BROKEN,
                                payload.chainLengthAtBreak(),
                                confirmed));
    }

    /**
     * Legacy deltas apply until the first complete revision in a game. From then on only snapshots
     * can advance the projection, including across chain replacements and consumer restarts.
     */
    private boolean applySnapshot(
            GameProjection game,
            UUID chainId,
            PublicChainState state,
            Optional<GameChain> previous,
            Integer targetEra,
            Predicate<PublicChainState> consistent) {
        var revision = previous.map(GameChain::revision).orElse(null);
        if (state == null) {
            return revision != null;
        }
        if (revision != null && state.revision() < revision) {
            return true;
        }
        validateChainSnapshot(chainId, state, consistent);
        var link = state.pendingLink();
        var incoming = new GameChain(
                game.gameId(),
                chainId,
                ChainStatus.valueOf(state.status().name()),
                state.length(),
                link == null ? null : new GameChain.PendingLink(link.eventId(), link.outcomeId(), targetEra),
                state.confirmedEventIds(),
                state.revision());
        var next = targetEra != null && isSupersededOrGameEnded(targetEra, game)
                ? incoming.withPendingLink(null)
                : incoming;
        if (revision != null && state.revision() == revision) {
            var current = previous.orElseThrow();
            if (next.equals(current)) {
                return true;
            }
            verifyReplay(current, incoming);
        }
        stores.gameChains().save(game.gameId(), next);
        stores.gameProjections().save(game);
        return true;
    }

    private static void verifyReplay(GameChain current, GameChain incoming) {
        var pending = current.pendingLink();
        // A snapshot stored before era tracking can acquire the era only from the same target.
        if (pending != null && pending.eraNumber() == null && incoming.pendingLink() != null) {
            current = current.withPendingLink(new GameChain.PendingLink(
                    pending.eventId(),
                    pending.outcomeId(),
                    incoming.pendingLink().eraNumber()));
        }
        if (!incoming.equals(current)) {
            throw new IllegalArgumentException("Conflicting chain revision");
        }
    }

    private static void validateChainSnapshot(
            UUID chainId, PublicChainState state, Predicate<PublicChainState> consistent) {
        if (!chainId.equals(state.chainId())
                || state.revision() < 1
                || state.confirmedEventIds().stream().distinct().count() != state.length()
                || state.length() != state.confirmedEventIds().size()
                || (state.pendingLink() != null && state.status() != PublicChainStatus.ACTIVE)
                || !consistent.test(state)) {
            throw new IllegalArgumentException("Inconsistent public chain state");
        }
    }

    /** Appends {@code linkedEventId} to the confirmed link events unless it is already there. */
    private static List<UUID> confirmedPlus(List<UUID> confirmedEventIds, UUID linkedEventId) {
        if (confirmedEventIds.contains(linkedEventId)) {
            return confirmedEventIds;
        }
        var grown = new ArrayList<>(confirmedEventIds);
        grown.add(linkedEventId);
        return List.copyOf(grown);
    }

    /** Keeps exactly the confirmed link events the chain still holds, truncating to {@code length}. */
    private static List<UUID> confirmedKept(List<UUID> confirmedEventIds, int length) {
        return confirmedEventIds.size() <= length
                ? confirmedEventIds
                : List.copyOf(confirmedEventIds.subList(0, length));
    }

    private static boolean namesPendingLink(GameChain chain, ChainLinkInvalidatedPayload payload) {
        var pending = chain.pendingLink();
        return pending != null
                && pending.eventId().equals(payload.invalidatedEventId())
                && pending.outcomeId().equals(payload.invalidatedOutcomeId());
    }

    private boolean isSameChain(Optional<GameChain> existing, UUID chainId) {
        return existing.isPresent() && existing.get().chainId().equals(chainId);
    }

    private boolean isStaleChainMessage(Optional<GameChain> existing, UUID chainId) {
        return isSameChain(existing, chainId) && existing.get().status() != ChainStatus.ACTIVE;
    }

    void applyParadoxDetected(ParadoxDetectedPayload payload) {
        var existing = lockGame(payload.gameId());
        if (isSupersededOrGameEnded(payload.eraNumber(), existing)) {
            log.warn(
                    "ParadoxDetected for past/ended era {} in game {} — skipping",
                    payload.eraNumber(),
                    payload.gameId());
            return;
        }
        for (var paradox : payload.paradoxes()) {
            stores.detectedParadoxes()
                    .saveIfAbsent(new DetectedParadox(
                            payload.gameId(),
                            payload.eraNumber(),
                            paradox.paradoxId(),
                            ParadoxType.valueOf(paradox.type().name()),
                            paradox.affectedEventId(),
                            paradox.affectedOutcomeIds()));
        }
    }

    void applyParadoxResolutionPhaseStarted(ParadoxResolutionPhaseStartedPayload payload, Instant occurredAt) {
        var existing = lockGame(payload.gameId());
        if (isSupersededOrGameEnded(payload.eraNumber(), existing)) {
            log.warn(
                    "ParadoxResolutionPhaseStarted for past/ended era {} in game {} — skipping",
                    payload.eraNumber(),
                    payload.gameId());
            return;
        }
        if (existing.eraNumber() == payload.eraNumber() && existing.phase() == Phase.PARADOX_RESOLUTION) {
            return;
        }
        var pending = closures(payload.gameId()).pending(payload.eraNumber(), payload.paradoxIds());
        if (pending.isEmpty()) {
            advanceToResolution(existing, payload.eraNumber());
            return;
        }
        var expiresAt = occurredAt == null ? null : occurredAt.plusSeconds(payload.timerSeconds());
        stores.gameProjections()
                .save(new GameProjection(
                        existing.gameId(),
                        payload.eraNumber(),
                        Phase.PARADOX_RESOLUTION,
                        pending,
                        existing.lastRoundSummary(),
                        existing.currentRoundNumber(),
                        null,
                        expiresAt,
                        existing.revision(),
                        existing.lastUpdatedAt(),
                        payload.affectedEventIds() == null ? List.of() : payload.affectedEventIds(),
                        existing.cascadedEventIds(),
                        existing.actionMode()));
    }

    void applyParadoxResolved(ParadoxResolvedPayload payload) {
        closeParadoxIds(payload.gameId(), payload.eraNumber(), List.of(payload.paradoxId()), null);
    }

    void applyParadoxCascaded(ParadoxCascadedPayload payload) {
        var paradoxIds = payload.paradoxIds();
        if (paradoxIds == null || paradoxIds.isEmpty()) {
            throw new IllegalArgumentException("A cascade requires paradoxIds");
        }
        closeParadoxIds(payload.gameId(), payload.eraNumber(), paradoxIds, payload.affectedEventId());
    }

    private void closeParadoxIds(UUID gameId, int eraNumber, List<UUID> paradoxIds, UUID cascadedEventId) {
        var existing = lockGame(gameId);
        if (isSupersededOrGameEnded(eraNumber, existing)) {
            log.warn("Paradox resolution for past/ended era {} in game {} — skipping", eraNumber, gameId);
            return;
        }
        var before = closures(gameId);
        var after = before.resolve(eraNumber, paradoxIds);
        if (!after.equals(before)) {
            stores.gameProjections().saveParadoxClosures(gameId, after);
        }
        var remaining = existing.eraNumber() == eraNumber
                ? after.pending(eraNumber, existing.pendingParadoxIds())
                : existing.pendingParadoxIds();
        if (!remaining.equals(existing.pendingParadoxIds())) {
            savePending(existing, eraNumber, remaining, cascadedEventId);
        } else if (cascadedEventId != null && !existing.cascadedEventIds().contains(cascadedEventId)) {
            stores.gameProjections().save(existing.withCascade(cascadedEventId));
        }
    }

    private void advanceToResolution(GameProjection existing, int eraNumber) {
        if (existing.eraNumber() != eraNumber || existing.phase() != Phase.RESOLUTION) {
            savePending(existing, eraNumber, List.of(), null);
        }
    }

    private void savePending(GameProjection existing, int eraNumber, List<UUID> stillPending, UUID cascadedEventId) {
        var next = existing.withPending(eraNumber, stillPending);
        if (cascadedEventId != null && !next.cascadedEventIds().contains(cascadedEventId)) {
            next = next.withCascade(cascadedEventId);
        }
        stores.gameProjections().save(next);
    }

    private GameProjection lockGame(UUID gameId) {
        return stores.gameProjections()
                .findByGameIdForUpdate(gameId)
                .orElseThrow(() -> new IllegalStateException("Game projection anchor was not created for " + gameId));
    }

    private boolean isSupersededOrGameEnded(int payloadEraNumber, GameProjection known) {
        return known.phase() == Phase.GAME_ENDED
                || payloadEraNumber < known.eraNumber()
                || (payloadEraNumber == known.eraNumber() && known.phase().isEraOver());
    }

    private boolean isStaleRoundSummary(RoundSummaryPublishedPayload payload, LastRoundSummary known) {
        return known != null
                && (payload.eraNumber() < known.eraNumber()
                        || (payload.eraNumber() == known.eraNumber() && payload.roundNumber() <= known.roundNumber()));
    }

    // isSupersededOrGameEnded only catches an era that has fully ended. A same-era message that targets a
    // phase the projection already passed (e.g. a redelivered EraStarted arriving during ACTION_ROUND_3, or
    // ResolutionStarted arriving during PARADOX_RESOLUTION) would otherwise silently roll phase backward.
    // PARADOX_RESOLUTION and RESOLUTION share a rank because closeParadoxId's own PARADOX_RESOLUTION ->
    // RESOLUTION transition is the legitimate forward move out of paradox handling, not a regression.
    private boolean regressesPhaseWithinEra(GameProjection known, int payloadEraNumber, Phase target) {
        return payloadEraNumber == known.eraNumber() && phaseRank(known.phase()) >= phaseRank(target);
    }

    private int phaseRank(Phase phase) {
        return switch (phase) {
            case LOBBY -> 0;
            case ERA_START, HAND_SELECTION -> 1;
            case ACTION_ROUND_1 -> 2;
            case ACTION_ROUND_2 -> 3;
            case ACTION_ROUND_3 -> 4;
            case RESOLUTION, PARADOX_RESOLUTION -> 5;
            case ERA_END -> 6;
            case GAME_ENDED -> 7;
        };
    }
}
