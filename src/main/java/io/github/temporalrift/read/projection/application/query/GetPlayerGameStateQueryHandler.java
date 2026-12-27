package io.github.temporalrift.read.projection.application.query;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import io.github.temporalrift.read.projection.application.ProjectionRepositories;
import io.github.temporalrift.read.projection.application.port.in.GameProjectionNotReadyException;
import io.github.temporalrift.read.projection.application.port.in.GetPlayerGameStateUseCase;
import io.github.temporalrift.read.projection.domain.model.DeclarationOffer;
import io.github.temporalrift.read.projection.domain.model.DeclarationWindow;
import io.github.temporalrift.read.projection.domain.model.DetectedParadox;
import io.github.temporalrift.read.projection.domain.model.GameActiveEvent;
import io.github.temporalrift.read.projection.domain.model.GamePlayer;
import io.github.temporalrift.read.projection.domain.model.GameProjection;
import io.github.temporalrift.read.projection.domain.model.ObjectiveBoard;
import io.github.temporalrift.read.projection.domain.model.Phase;
import io.github.temporalrift.read.projection.domain.model.PlayerGameState;
import io.github.temporalrift.read.projection.domain.model.PlayerNotInGameException;
import io.github.temporalrift.read.projection.domain.model.PlayerSubmission;
import io.github.temporalrift.read.projection.domain.model.PublicBand;
import io.github.temporalrift.read.projection.domain.model.ResolutionCardOffer;
import io.github.temporalrift.read.projection.domain.model.RevealedIntelEntry;
import io.github.temporalrift.read.projection.domain.model.RoundActionMode;
import io.github.temporalrift.read.projection.domain.model.RoundPlan;
import io.github.temporalrift.read.projection.domain.model.RoundReadiness;
import io.github.temporalrift.read.projection.domain.model.SpecialAvailability;
import io.github.temporalrift.read.projection.domain.model.SpecialAvailabilityReport;
import io.github.temporalrift.read.projection.domain.model.TerminalResult;

@Service
class GetPlayerGameStateQueryHandler implements GetPlayerGameStateUseCase {

    private final ProjectionRepositories stores;

    GetPlayerGameStateQueryHandler(ProjectionRepositories stores) {
        this.stores = stores;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Result get(UUID gameId, UUID playerId) {
        var playerGameState = stores.playerGameStates()
                .findByGameIdAndPlayerId(gameId, playerId)
                .orElseThrow(() -> new PlayerNotInGameException(gameId, playerId));
        var gameProjection = stores.gameProjections()
                .findByGameId(gameId)
                .orElseThrow(() -> new PlayerNotInGameException(gameId, playerId));
        var activeEvents = stores.gameActiveEvents().findByGameId(gameId);
        var objectives = objectiveView(gameProjection, playerId, activeEvents);
        var terminal = terminalResult(gameProjection);
        var players = stores.gamePlayers().findByGameId(gameId);
        var myRevealedIntel = duringOpenEra(
                gameProjection, era -> combinedIntel(gameId, playerId, era), List.<RevealedIntelEntry>of());
        var myJammedUntilRound =
                playerGameState.effectiveJammedUntilRound(gameProjection.eraNumber(), gameProjection.phase());
        var inActionRound = isActionRound(gameProjection.phase());
        var finalEra = objectives.rules().maxEras();
        var actionRound = actionRoundView(gameProjection, playerGameState, myJammedUntilRound, finalEra);
        var paradoxOpen = gameProjection.phase() == Phase.PARADOX_RESOLUTION
                && !gameProjection.pendingParadoxIds().isEmpty();
        var declarationWindow = openDeclarationWindow(gameProjection);
        var mySubmissions =
                duringOpenEra(gameProjection, era -> mySubmissions(gameId, playerId, era), List.<PlayerSubmission>of());

        var pending = playerGameState.openSelection(gameProjection);
        return new Result(
                gameId,
                gameProjection.eraNumber(),
                pending == null ? gameProjection.phase() : Phase.HAND_SELECTION,
                playerGameState.myFaction(),
                playerGameState.myHand(),
                pending,
                myRevealedIntel,
                players,
                activeEvents,
                gameProjection.lastRoundSummary(),
                myJammedUntilRound,
                stores.gameChains()
                        .findByGameId(gameId)
                        .map(chain -> chain.visibleIn(gameProjection))
                        .orElse(null),
                gameProjection.revision(),
                gameProjection.lastUpdatedAt(),
                // The paradox phase carries no round of its own; the last open action round stays the
                // coordinate so stale-submission guards keep working until the era closes.
                inActionRound || paradoxOpen ? gameProjection.currentRoundNumber() : null,
                pending == null ? null : pending.expiresAt(),
                actionRound.open() ? gameProjection.actionRoundExpiresAt() : null,
                declarationWindow.map(DeclarationWindow::expiresAt).orElse(null),
                paradoxOpen ? gameProjection.paradoxResolutionExpiresAt() : null,
                declarationWindow.isPresent(),
                declarationWindow
                        .map(window -> eligibleDeclarationModes(gameId, playerId, window.eraNumber()))
                        .orElse(null),
                paradoxOpen,
                paradoxOpen ? openParadoxes(gameId, gameProjection.pendingParadoxIds()) : List.of(),
                publicBands(gameProjection),
                duringOpenEra(
                        gameProjection,
                        era -> stores.publicDeclarations().findByGameIdAndEraNumber(gameId, era),
                        List.of()),
                duringOpenEra(
                        gameProjection, era -> stores.exposeFacts().findByGameIdAndEraNumber(gameId, era), List.of()),
                mySubmissions,
                terminal,
                duringOpenEra(
                        gameProjection,
                        era -> stores.foresightPreviews()
                                .findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, era)
                                .orElse(null),
                        null),
                paradoxOpen
                        ? progress(
                                gameId,
                                gameProjection.eraNumber(),
                                PlayerSubmission.SubmissionWindow.PARADOX_RESOLUTION,
                                players)
                        : null,
                paradoxOpen ? gameProjection.affectedEventIds() : List.of(),
                gameProjection.cascadedEventIds(),
                paradoxOpen
                        ? eligibleResolutionCards(gameId, playerId, gameProjection.eraNumber(), mySubmissions)
                                .orElse(null)
                        : null,
                actionRound.availability(),
                actionRound.mode(),
                actionRound.plan(),
                actionRound.readyIds(),
                objectives);
    }

    private ObjectiveBoard.View objectiveView(GameProjection game, UUID playerId, List<GameActiveEvent> activeEvents) {
        var view = stores.gameProjections()
                .objectives(game.gameId())
                .map(board -> board.view(game, playerId))
                .orElseThrow(GameProjectionNotReadyException::new);
        if (!game.phase().isEraOver() && game.eraNumber() > 0 && !view.ready(activeEvents)) {
            throw new GameProjectionNotReadyException();
        }
        return view;
    }

    private List<PublicBand> publicBands(GameProjection game) {
        if (game.phase().isEraOver() || !bandsVisible(game)) {
            return List.of();
        }
        return stores.publicBands().findByGameIdAndEraNumber(game.gameId(), game.eraNumber());
    }

    private static boolean bandsVisible(GameProjection game) {
        return switch (game.phase()) {
            case ACTION_ROUND_3, PARADOX_RESOLUTION, RESOLUTION -> true;
            default ->
                game.lastRoundSummary() != null
                        && game.lastRoundSummary().eraNumber() == game.eraNumber()
                        && game.lastRoundSummary().roundNumber() >= 2;
        };
    }

    private record ActionRoundView(
            RoundActionMode mode,
            boolean open,
            List<SpecialAvailability> availability,
            RoundPlan.View plan,
            List<UUID> readyIds) {}

    private ActionRoundView actionRoundView(
            GameProjection game, PlayerGameState player, Integer jammedUntilRound, int finalEra) {
        var mode = RoundActionMode.TWO_SLOT;
        if (!isActionRound(game.phase())) {
            return new ActionRoundView(mode, false, null, null, null);
        }
        var readiness =
                stores.roundPlans().findReadiness(game.gameId()).orElseGet(() -> new RoundReadiness(game.gameId()));
        var roundNumber = game.currentRoundNumber();
        if (roundNumber == null
                || readiness.closedFor(game.eraNumber(), roundNumber)
                || summaryCloses(game, roundNumber)) {
            return new ActionRoundView(mode, false, null, null, null);
        }
        var readyIds = readiness.readyPlayerIdsFor(game.eraNumber(), roundNumber);
        var availability = currentRoundAvailability(game, player.playerId());
        var plan = roundPlan(game, player, availability, readyIds, jammedUntilRound, finalEra);
        return new ActionRoundView(mode, true, availability, plan, readyIds);
    }

    private static boolean summaryCloses(GameProjection game, int roundNumber) {
        var summary = game.lastRoundSummary();
        return summary != null && summary.eraNumber() == game.eraNumber() && summary.roundNumber() >= roundNumber;
    }

    private RoundPlan.View roundPlan(
            GameProjection game,
            PlayerGameState player,
            List<SpecialAvailability> availability,
            List<UUID> readyIds,
            Integer jammedUntilRound,
            int finalEra) {
        var playerId = player.playerId();
        var plans = stores.roundPlans().findActorPlans(game.gameId(), playerId, game.eraNumber());
        var locked = plans.stream()
                .filter(plan -> Objects.equals(game.currentRoundNumber(), plan.roundNumber()))
                .findFirst()
                .orElse(null);
        if (locked != null) {
            return new RoundPlan.View(
                    false, false, locked.planId(), locked.card(), locked.special(), locked.declaration());
        }
        var declaration = Objects.equals(game.currentRoundNumber(), 1)
                ? stores.publicDeclarations().findByGameIdAndEraNumber(game.gameId(), game.eraNumber()).stream()
                        .filter(value -> value.playerId().equals(playerId))
                        .map(value -> new RoundPlan.Declaration(
                                DeclarationOffer.Mode.valueOf(value.mode()),
                                value.targetEventId(),
                                value.targetOutcomeId()))
                        .findFirst()
                        .orElse(null)
                : null;
        var ready = readyIds.contains(playerId);
        var cardAvailable = !ready
                && player.myHand().stream().anyMatch(card -> card.isPlayable(game.phase(), game.eraNumber(), finalEra));
        var specialAvailable = !ready
                && declaration == null
                && jammedUntilRound == null
                && availability != null
                && availability.stream().anyMatch(SpecialAvailability::available);
        return new RoundPlan.View(cardAvailable, specialAvailable, null, null, null, declaration);
    }

    private TerminalResult terminalResult(GameProjection projection) {
        return projection.phase() == Phase.GAME_ENDED
                ? stores.terminalResults().findByGameId(projection.gameId()).orElse(null)
                : null;
    }

    private List<PlayerSubmission> mySubmissions(UUID gameId, UUID playerId, int eraNumber) {
        return stores.playerSubmissions().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, eraNumber);
    }

    /** Absent unless the caller's stored report is for exactly the round now open. */
    private List<SpecialAvailability> currentRoundAvailability(GameProjection projection, UUID playerId) {
        return stores.specialAvailabilities()
                .findByGameIdAndPlayerId(projection.gameId(), playerId)
                .filter(report -> projection.currentRoundNumber() != null
                        && report.isFor(projection.eraNumber(), projection.currentRoundNumber()))
                .map(SpecialAvailabilityReport::specials)
                .orElse(null);
    }

    /** The event-backed window fact is removed when the declaration window closes. */
    private Optional<DeclarationWindow> openDeclarationWindow(GameProjection projection) {
        return stores.declarationWindows().findByGameIdAndEraNumber(projection.gameId(), projection.eraNumber());
    }

    private List<DeclarationOffer.Mode> eligibleDeclarationModes(UUID gameId, UUID playerId, int eraNumber) {
        return stores.declarationOffers()
                .findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, eraNumber)
                .map(DeclarationOffer::eligibleModes)
                .orElse(List.of());
    }

    /** Empty when no offer is open for the caller; an open offer may still list no cards. */
    private Optional<List<ResolutionCardOffer.Card>> eligibleResolutionCards(
            UUID gameId, UUID playerId, int eraNumber, List<PlayerSubmission> mySubmissions) {
        var alreadyResolved = mySubmissions.stream()
                .anyMatch(submission -> submission.window() == PlayerSubmission.SubmissionWindow.PARADOX_RESOLUTION);
        if (alreadyResolved) {
            return Optional.empty();
        }
        return stores.resolutionCardOffers()
                .findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, eraNumber)
                .map(ResolutionCardOffer::cards);
    }

    /** Pending paradoxes in phase-start order; one without recorded detail is omitted rather than invented. */
    private List<DetectedParadox> openParadoxes(UUID gameId, List<UUID> pendingParadoxIds) {
        var detected = stores.detectedParadoxes().findByGameIdAndParadoxIds(gameId, pendingParadoxIds).stream()
                .collect(Collectors.toMap(DetectedParadox::paradoxId, Function.identity()));
        return pendingParadoxIds.stream()
                .map(detected::get)
                .filter(Objects::nonNull)
                .toList();
    }

    private Result.SubmissionProgress progress(
            UUID gameId, int eraNumber, PlayerSubmission.SubmissionWindow window, List<GamePlayer> players) {
        var submitted = Set.copyOf(stores.playerSubmissions().findSubmittedPlayerIds(gameId, eraNumber, window));
        var pending = players.stream()
                .map(GamePlayer::playerId)
                .filter(id -> !submitted.contains(id))
                .toList();
        return new Result.SubmissionProgress(players.size() - pending.size(), players.size(), pending);
    }

    /** Era-scoped state is served only while its era is open; an ended era's rows are never read. */
    private static <T> T duringOpenEra(GameProjection projection, IntFunction<T> currentEraRead, T whenEraOver) {
        return projection.phase().isEraOver() ? whenEraOver : currentEraRead.apply(projection.eraNumber());
    }

    private static boolean isActionRound(Phase phase) {
        return phase == Phase.ACTION_ROUND_1 || phase == Phase.ACTION_ROUND_2 || phase == Phase.ACTION_ROUND_3;
    }

    private List<RevealedIntelEntry> combinedIntel(UUID gameId, UUID playerId, int eraNumber) {
        var intel = new ArrayList<RevealedIntelEntry>(
                stores.revealedProbabilityIntel().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, eraNumber));
        intel.addAll(stores.revealedInfluenceIntel().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, eraNumber));
        intel.addAll(stores.revealedHandCardIntel().findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, eraNumber));
        intel.sort(Comparator.comparing(RevealedIntelEntry::eventId));
        return List.copyOf(intel);
    }
}
