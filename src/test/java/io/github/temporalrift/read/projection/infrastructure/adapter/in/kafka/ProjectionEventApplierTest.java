package io.github.temporalrift.read.projection.infrastructure.adapter.in.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActionFamily;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActionRoundStartedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActivistDeclarationMode;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActivistDeclarationRecordedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardCategory;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardPlayedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.DeclarationOptionsOfferedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.DeclarationWindowOpenedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ExposeBehaviorChangedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ExposeInfluenceSignature;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ExposeSignatureRevealedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.HandCardInterceptedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.InfluenceSignatureType;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.InfluenceTracedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.InterceptedHandCard;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ParadoxResolutionCardPlayedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.PlayerJammedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ReportedSpecialAvailability;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.RoundSummaryPublishedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.SpecialAction;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.SpecialActionAvailabilityReportedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.SpecialActionPlayedPayload;
import io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.SpecialActionUnavailableReason;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.EraStandingsUpdatedPayload;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.ScoreUpdate;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.ScoresUpdatedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.EraEndedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.EraStartedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.EventsDrawnFutureEvent;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.EventsDrawnOutcome;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.EventsDrawnPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.Faction;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.FactionAssignedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.FactionRevealedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.FactionRevealedPlayerFactionResult;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.ForesightRevealedEvent;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.ForesightRevealedOutcome;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.ForesightRevealedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.GameEndedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.GameEndedPlayerScoreResult;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.GameStartedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.GameStartedPlayer;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.HandDealtCardInstance;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.HandDealtPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.HandSelectedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.HandSelectionOrigin;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.ObjectiveMarkRules;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.PlayerDisconnectedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.ResolutionStartedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.TimelineCollapsedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.TimelineStabilizedPayload;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.TimelineStabilizedPlayerFactionResult;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.WinCondition;
import io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.WinConditionMetPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.AdjustedBandsPublishedEventBandState;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.AdjustedBandsPublishedOutcomeBandState;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.AdjustedBandsPublishedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.AnnihilationResolvedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainBrokenPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainCompletedChainLink;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainCompletedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkAddedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkInvalidatedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainLinkThreadedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ChainReAnchoredPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.EraResolutionCompletedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.OutcomeAppliedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.OutcomeTarget;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxCascadedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxDetectedParadox;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxDetectedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxResolutionPhaseStartedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxResolvedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ProbabilityStateRevealedOutcomeState;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ProbabilityStateRevealedPayload;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.PublicChainState;
import io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.PublicChainStatus;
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
import io.github.temporalrift.read.projection.domain.model.RoundActionSummary;
import io.github.temporalrift.read.projection.domain.model.SpecialAvailability;
import io.github.temporalrift.read.projection.domain.model.SpecialAvailabilityReport;
import io.github.temporalrift.read.projection.domain.model.TerminalResult;
import io.github.temporalrift.read.projection.domain.model.VictoryRules;
import io.github.temporalrift.read.projection.domain.port.out.BlockedAnnihilationRepository;
import io.github.temporalrift.read.projection.domain.port.out.DeclarationOfferRepository;
import io.github.temporalrift.read.projection.domain.port.out.DeclarationWindowRepository;
import io.github.temporalrift.read.projection.domain.port.out.DetectedParadoxRepository;
import io.github.temporalrift.read.projection.domain.port.out.ExposeFactRepository;
import io.github.temporalrift.read.projection.domain.port.out.ForesightPreviewRepository;
import io.github.temporalrift.read.projection.domain.port.out.GameActiveEventRepository;
import io.github.temporalrift.read.projection.domain.port.out.GameChainRepository;
import io.github.temporalrift.read.projection.domain.port.out.GamePlayerRepository;
import io.github.temporalrift.read.projection.domain.port.out.GameProjectionRepository;
import io.github.temporalrift.read.projection.domain.port.out.GameVictoryRulesRepository;
import io.github.temporalrift.read.projection.domain.port.out.PlayerGameStateRepository;
import io.github.temporalrift.read.projection.domain.port.out.PlayerSubmissionRepository;
import io.github.temporalrift.read.projection.domain.port.out.PublicBandRepository;
import io.github.temporalrift.read.projection.domain.port.out.PublicDeclarationRepository;
import io.github.temporalrift.read.projection.domain.port.out.ResolutionCardOfferRepository;
import io.github.temporalrift.read.projection.domain.port.out.RevealedHandCardIntelRepository;
import io.github.temporalrift.read.projection.domain.port.out.RevealedInfluenceIntelRepository;
import io.github.temporalrift.read.projection.domain.port.out.RevealedProbabilityIntelRepository;
import io.github.temporalrift.read.projection.domain.port.out.RoundPlanRepository;
import io.github.temporalrift.read.projection.domain.port.out.SpecialAvailabilityRepository;
import io.github.temporalrift.read.projection.domain.port.out.TerminalResultRepository;

@ExtendWith(MockitoExtension.class)
class ProjectionEventApplierTest {

    @Mock
    GameProjectionRepository gameProjections;

    @Mock
    GamePlayerRepository gamePlayers;

    @Mock
    GameActiveEventRepository gameActiveEvents;

    @Mock
    PlayerGameStateRepository playerGameStates;

    @Mock
    RevealedProbabilityIntelRepository revealedProbabilityIntel;

    @Mock
    RevealedInfluenceIntelRepository revealedInfluenceIntel;

    @Mock
    RevealedHandCardIntelRepository revealedHandCardIntel;

    @Mock
    ForesightPreviewRepository foresightPreviews;

    @Mock
    GameChainRepository gameChains;

    @Mock
    PublicBandRepository publicBands;

    @Mock
    PublicDeclarationRepository publicDeclarations;

    @Mock
    ExposeFactRepository exposeFacts;

    @Mock
    PlayerSubmissionRepository playerSubmissions;

    @Mock
    DeclarationWindowRepository declarationWindows;

    @Mock
    DeclarationOfferRepository declarationOffers;

    @Mock
    ResolutionCardOfferRepository resolutionCardOffers;

    @Mock
    DetectedParadoxRepository detectedParadoxes;

    @Mock
    TerminalResultRepository terminalResults;

    @Mock
    SpecialAvailabilityRepository specialAvailabilities;

    @Mock
    GameVictoryRulesRepository victoryRules;

    @Mock
    BlockedAnnihilationRepository blockedAnnihilations;

    @Mock
    RoundPlanRepository roundPlans;

    private ProjectionEventApplier applier;

    private final UUID gameId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        lenient()
                .when(gameProjections.findByGameIdForUpdate(gameId))
                .thenReturn(Optional.of(new GameProjection(gameId, 0, Phase.LOBBY)));
        applier = new ProjectionEventApplier(new ProjectionRepositories(
                gameProjections,
                gamePlayers,
                gameActiveEvents,
                playerGameStates,
                revealedProbabilityIntel,
                revealedInfluenceIntel,
                revealedHandCardIntel,
                foresightPreviews,
                gameChains,
                publicBands,
                publicDeclarations,
                exposeFacts,
                playerSubmissions,
                declarationWindows,
                declarationOffers,
                resolutionCardOffers,
                detectedParadoxes,
                terminalResults,
                specialAvailabilities,
                victoryRules,
                blockedAnnihilations,
                roundPlans));
    }

    private SpecialActionAvailabilityReportedPayload availabilityFact(UUID playerId, int eraNumber, int roundNumber) {
        return new SpecialActionAvailabilityReportedPayload(
                gameId,
                eraNumber,
                roundNumber,
                playerId,
                List.of(
                        new ReportedSpecialAvailability(
                                SpecialAction.ANNIHILATE,
                                false,
                                null,
                                SpecialActionUnavailableReason.NOT_ELIGIBLE_THIS_ROUND),
                        new ReportedSpecialAvailability(SpecialAction.CORRUPT, true, null, null),
                        new ReportedSpecialAvailability(SpecialAction.CASCADE, true, null, null)));
    }

    private SpecialAvailabilityReport storedAvailability(UUID playerId, int eraNumber, int roundNumber) {
        return new SpecialAvailabilityReport(
                gameId, playerId, eraNumber, roundNumber, List.of(new SpecialAvailability("CORRUPT", true, null)));
    }

    @Test
    void applySpecialActionAvailabilityReported_storesTheFactInOrderWithoutAnyPlayerState() {
        var playerId = UUID.randomUUID();
        given(specialAvailabilities.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());

        applier.applySpecialActionAvailabilityReported(availabilityFact(playerId, 1, 1));

        verify(specialAvailabilities)
                .save(new SpecialAvailabilityReport(
                        gameId,
                        playerId,
                        1,
                        1,
                        List.of(
                                new SpecialAvailability("ANNIHILATE", false, "NOT_ELIGIBLE_THIS_ROUND"),
                                new SpecialAvailability("CORRUPT", true, null),
                                new SpecialAvailability("CASCADE", true, null))));
        verifyNoInteractions(playerGameStates);
    }

    @Test
    void applySpecialActionAvailabilityReported_laterRoundReplacesEarlier() {
        var playerId = UUID.randomUUID();
        given(specialAvailabilities.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(storedAvailability(playerId, 1, 1)));

        applier.applySpecialActionAvailabilityReported(availabilityFact(playerId, 1, 2));

        verify(specialAvailabilities).save(any(SpecialAvailabilityReport.class));
    }

    @Test
    void applySpecialActionAvailabilityReported_lateEarlierRoundKeepsTheNewerFact() {
        var playerId = UUID.randomUUID();
        given(specialAvailabilities.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(storedAvailability(playerId, 1, 2)));

        applier.applySpecialActionAvailabilityReported(availabilityFact(playerId, 1, 1));

        verify(specialAvailabilities, never()).save(any());
    }

    @Test
    void applySpecialActionAvailabilityReported_laterEraOutranksAHigherRoundOfAnEarlierEra() {
        var playerId = UUID.randomUUID();
        given(specialAvailabilities.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(storedAvailability(playerId, 1, 3)));

        applier.applySpecialActionAvailabilityReported(availabilityFact(playerId, 2, 1));

        verify(specialAvailabilities).save(any(SpecialAvailabilityReport.class));
    }

    @Test
    void applySpecialActionAvailabilityReported_earlierEraNeverReplacesALaterEra() {
        var playerId = UUID.randomUUID();
        given(specialAvailabilities.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(storedAvailability(playerId, 2, 1)));

        applier.applySpecialActionAvailabilityReported(availabilityFact(playerId, 1, 3));

        verify(specialAvailabilities, never()).save(any());
    }

    @Test
    void applyGameStarted_createsOneNamedRowPerPlayerAndSavesVictory() {
        var player1 = UUID.randomUUID();
        var player2 = UUID.randomUUID();
        given(gamePlayers.findByGameIdAndPlayerId(eq(gameId), any())).willReturn(Optional.empty());
        given(playerGameStates.findByGameIdAndPlayerId(eq(gameId), any())).willReturn(Optional.empty());

        applier.applyGameStarted(new GameStartedPayload(
                gameId,
                UUID.randomUUID(),
                List.of(new GameStartedPlayer(player1, "Ada"), new GameStartedPlayer(player2, "Ben")),
                3,
                30,
                new io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.VictoryRules(
                        io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.StandingsFormat.TOTAL,
                        null,
                        true,
                        20),
                null));

        then(victoryRules)
                .should()
                .saveIfAbsent(new VictoryRules(gameId, VictoryRules.StandingsFormat.TOTAL, null, true, 20));
        then(gamePlayers).should().save(gameId, new GamePlayer(player1, 0, true, null, "Ada", 0));
        then(gamePlayers).should().save(gameId, new GamePlayer(player2, 0, true, null, "Ben", 1));
        then(playerGameStates).should().save(new PlayerGameState(gameId, player1, null, List.of()));
        then(playerGameStates).should().save(new PlayerGameState(gameId, player2, null, List.of()));
    }

    @Test
    void applyGameStarted_redeliveryDoesNotTouchTheStoredProjection() {
        var playerId = UUID.randomUUID();
        var existing = new GameProjection(gameId, 1, Phase.ACTION_ROUND_1);
        given(gameProjections.findByGameIdForUpdate(gameId)).willReturn(Optional.of(existing));
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());

        applier.applyGameStarted(new GameStartedPayload(
                gameId, UUID.randomUUID(), List.of(new GameStartedPlayer(playerId, "Ada")), 3, 30, null, null));

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void pinningTheObjectiveEditionAdvancesFreshnessOnce() {
        var start =
                new GameStartedPayload(gameId, UUID.randomUUID(), List.of(), 3, 30, null, new ObjectiveMarkRules(5, 1));
        var pinned = new ObjectiveBoard().pin(new ObjectiveBoard.Rules(5, 1));
        given(gameProjections.objectives(gameId)).willReturn(Optional.empty()).willReturn(Optional.of(pinned));
        applier.applyGameStarted(start);
        applier.applyGameStarted(start);
        verify(gameProjections).saveObjectives(gameId, pinned);
        verify(gameProjections).save(any());
    }

    @Test
    void applyGameStarted_withoutVictoryStillInitializesParticipantState() {
        var playerId = UUID.randomUUID();
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());

        applier.applyGameStarted(new GameStartedPayload(
                gameId, UUID.randomUUID(), List.of(new GameStartedPlayer(playerId, "Ada")), 3, 30, null, null));

        then(gameProjections).should(never()).save(any());
        then(gamePlayers).should().save(gameId, new GamePlayer(playerId, 0, true, null, "Ada", 0));
        then(playerGameStates).should().save(new PlayerGameState(gameId, playerId, null, List.of()));
    }

    @Test
    void applyGameStarted_withContractMaxLengthName_storesItUnchanged() {
        var player1 = UUID.randomUUID();
        var player2 = UUID.randomUUID();
        var maxName = "A".repeat(32);
        var otherMaxName = "B".repeat(32);
        given(gamePlayers.findByGameIdAndPlayerId(eq(gameId), any())).willReturn(Optional.empty());
        given(playerGameStates.findByGameIdAndPlayerId(eq(gameId), any())).willReturn(Optional.empty());

        applier.applyGameStarted(new GameStartedPayload(
                gameId,
                UUID.randomUUID(),
                List.of(new GameStartedPlayer(player1, maxName), new GameStartedPlayer(player2, otherMaxName)),
                3,
                30,
                null,
                null));

        then(gamePlayers).should().save(gameId, new GamePlayer(player1, 0, true, null, maxName, 0));
        then(gamePlayers).should().save(gameId, new GamePlayer(player2, 0, true, null, otherMaxName, 1));
    }

    @Test
    void applyGameStarted_afterActionRoundStartedAlreadyArrived_preservesNewerProjectionAndPlayerState() {
        var playerId = UUID.randomUUID();
        var existingProjection = new GameProjection(gameId, 1, Phase.ACTION_ROUND_1);
        var hand = List.of(new HandCard(UUID.randomUUID(), "PUSH"));
        var pendingHand = new PendingHandSelection(
                List.of(new PendingHandCard(UUID.randomUUID(), "SWING", "II", 0)),
                Instant.parse("2030-01-01T00:00:00Z"));
        var existingPlayerState = new PlayerGameState(gameId, playerId, "ERASERS", hand, pendingHand);
        var existingPlayer = new GamePlayer(playerId, 7, false, "ERASERS");
        given(gameProjections.findByGameIdForUpdate(gameId)).willReturn(Optional.of(existingProjection));
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.of(existingPlayerState));
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.of(existingPlayer));

        applier.applyGameStarted(new GameStartedPayload(
                gameId, UUID.randomUUID(), List.of(new GameStartedPlayer(playerId, "Ada")), 3, 30, null, null));

        then(gameProjections).should(never()).save(any());
        then(playerGameStates).should().save(existingPlayerState);
        then(gamePlayers)
                .should()
                .save(gameId, existingPlayer.withPlayerName("Ada").withSeatIndex(0));
    }

    @Test
    void applyGameStarted_afterFactionAssignedAlreadyArrived_preservesFactionRatherThanResetting() {
        var playerId = UUID.randomUUID();
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of())));
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());

        applier.applyGameStarted(new GameStartedPayload(
                gameId, UUID.randomUUID(), List.of(new GameStartedPlayer(playerId, "Ada")), 3, 30, null, null));

        then(playerGameStates).should().save(new PlayerGameState(gameId, playerId, "ERASERS", List.of()));
    }

    @Test
    void applyGameStarted_afterHandDealtAlreadyArrived_preservesHandRatherThanResetting() {
        var playerId = UUID.randomUUID();
        var card = new HandCard(UUID.randomUUID(), "PUSH");
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of(card))));
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());

        applier.applyGameStarted(new GameStartedPayload(
                gameId, UUID.randomUUID(), List.of(new GameStartedPlayer(playerId, "Ada")), 3, 30, null, null));

        then(playerGameStates).should().save(new PlayerGameState(gameId, playerId, null, List.of(card)));
    }

    @Test
    void applyGameStarted_afterPlayerDisconnectedAlreadyArrived_preservesConnectionStateRatherThanResetting() {
        var playerId = UUID.randomUUID();
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new GamePlayer(playerId, 0, false, null)));
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());

        applier.applyGameStarted(new GameStartedPayload(
                gameId, UUID.randomUUID(), List.of(new GameStartedPlayer(playerId, "Ada")), 3, 30, null, null));

        then(gamePlayers).should().save(gameId, new GamePlayer(playerId, 0, false, null, "Ada", 0));
    }

    @Test
    void applyFactionAssigned_updatesOnlyThatPlayersOwnFaction() {
        var playerId = UUID.randomUUID();
        var existing = new PlayerGameState(gameId, playerId, null, List.of());
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.of(existing));

        applier.applyFactionAssigned(new FactionAssignedPayload(gameId, playerId, Faction.ERASERS));

        then(playerGameStates).should().save(new PlayerGameState(gameId, playerId, "ERASERS", List.of()));
    }

    @Test
    void applyFactionAssigned_arrivesBeforeGameStarted_createsRowRatherThanDropping() {
        // IncompleteEventPublicationResubmitter can resubmit a failed send out of original order, so
        // FactionAssigned reaching read-service before GameStarted's row exists is a real possibility,
        // not just a hypothetical — it must not be silently dropped.
        var playerId = UUID.randomUUID();
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());

        applier.applyFactionAssigned(new FactionAssignedPayload(gameId, playerId, Faction.ERASERS));

        then(playerGameStates).should().save(new PlayerGameState(gameId, playerId, "ERASERS", List.of()));
    }

    @Test
    void applyPlayerJammed_setsJamFieldsFromPayload() {
        var playerId = UUID.randomUUID();
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of())));

        applier.applyPlayerJammed(new PlayerJammedPayload(gameId, 2, playerId, 3));
        var ordered = inOrder(gameProjections, playerGameStates);
        ordered.verify(gameProjections).findByGameIdForUpdate(gameId);
        ordered.verify(playerGameStates).findByGameIdAndPlayerId(gameId, playerId);

        var captor = ArgumentCaptor.forClass(PlayerGameState.class);
        then(playerGameStates).should().save(captor.capture());
        assertThat(captor.getValue().jammedEraNumber()).isEqualTo(2);
        assertThat(captor.getValue().jammedUntilRound()).isEqualTo(3);
    }

    // IncompleteEventPublicationResubmitter can resubmit a failed send out of original order, so a stale
    // era-1 PlayerJammed arriving after an era-2 one was already recorded is a real possibility — it must not
    // revert the player's already-superseded jam back to the earlier era's values.
    @Test
    void applyPlayerJammed_arrivingAfterANewerEraJam_isIgnored() {
        var playerId = UUID.randomUUID();
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of(), null, 2, 3)));

        applier.applyPlayerJammed(new PlayerJammedPayload(gameId, 1, playerId, 2));

        then(playerGameStates).should(never()).save(any());
    }

    @Test
    void applyPlayerJammed_arrivesBeforeGameStarted_createsRowRatherThanDropping() {
        var playerId = UUID.randomUUID();
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());

        applier.applyPlayerJammed(new PlayerJammedPayload(gameId, 1, playerId, 2));

        var captor = ArgumentCaptor.forClass(PlayerGameState.class);
        then(playerGameStates).should().save(captor.capture());
        assertThat(captor.getValue().jammedEraNumber()).isEqualTo(1);
        assertThat(captor.getValue().jammedUntilRound()).isEqualTo(2);
    }

    // An unrelated per-player event (e.g. a card played the same round) must not silently wipe a jam that
    // hasn't been read yet — every reconstruction site must pass the existing jam fields through.
    @Test
    void applyCardPlayed_preservesAnAlreadyRecordedJam() {
        var playerId = UUID.randomUUID();
        var playedCard = new HandCard(UUID.randomUUID(), "PUSH");
        var existing = new PlayerGameState(gameId, playerId, "ERASERS", List.of(playedCard), null, 1, 2);
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.of(existing));
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applyCardPlayed(new CardPlayedPayload(
                gameId,
                1,
                1,
                playerId,
                playedCard.cardInstanceId(),
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardType.PUSH,
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardGrade.II,
                null,
                List.of(),
                null,
                null,
                null,
                null,
                null));

        var captor = ArgumentCaptor.forClass(PlayerGameState.class);
        then(playerGameStates).should().save(captor.capture());
        assertThat(captor.getValue().jammedEraNumber()).isEqualTo(1);
        assertThat(captor.getValue().jammedUntilRound()).isEqualTo(2);
    }

    @Test
    void applyEraStarted_setsEraNumberAndPhase() {
        applier.applyEraStarted(new EraStartedPayload(gameId, 2, List.of(), List.of(UUID.randomUUID())));

        then(gameProjections).should().save(new GameProjection(gameId, 2, Phase.ERA_START));
    }

    @Test
    void applyEraStarted_redeliveredForAnAlreadySupersededEra_isSkipped() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 3, Phase.ACTION_ROUND_1)));

        applier.applyEraStarted(new EraStartedPayload(gameId, 2, List.of(), List.of(UUID.randomUUID())));

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyEraStarted_redeliveredMidWayThroughTheSameEra_doesNotRollPhaseBackward() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_3)));

        applier.applyEraStarted(new EraStartedPayload(gameId, 2, List.of(), List.of(UUID.randomUUID())));

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyEventsDrawn_forAnEraAlreadyClearedByEraEnded_doesNotRepopulateActiveEvents() {
        var eventId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ERA_END)));
        var payload = new EventsDrawnPayload(
                gameId,
                1,
                List.of(new EventsDrawnFutureEvent(
                        eventId,
                        null,
                        null,
                        null,
                        "Title",
                        List.of(),
                        io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CarryOverState.FRESH)));

        applier.applyEventsDrawn(payload);

        then(gameActiveEvents).should(never()).save(any(), any());
    }

    @Test
    void applyEventsDrawn_savesOneActiveEventPerDrawnEvent() {
        var eventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        var payload = new EventsDrawnPayload(
                gameId,
                1,
                List.of(new EventsDrawnFutureEvent(
                        eventId,
                        null,
                        null,
                        null,
                        "Title",
                        List.of(new EventsDrawnOutcome(outcomeId, null, "desc", 50)),
                        io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CarryOverState.FRESH)));

        applier.applyEventsDrawn(payload);

        var captor = ArgumentCaptor.forClass(GameActiveEvent.class);
        then(gameActiveEvents).should().save(eq(gameId), captor.capture());
        assertThat(captor.getValue().eventId()).isEqualTo(eventId);
        assertThat(captor.getValue().carryOverState()).isEqualTo(CarryOverState.FRESH);
        assertThat(captor.getValue().outcomes()).containsExactly(new EventOutcome(outcomeId, "desc", 50));
    }

    @Test
    void applyEventsDrawn_preservesStalledCarryOverState() {
        var eventId = UUID.randomUUID();
        var payload = new EventsDrawnPayload(
                gameId,
                2,
                List.of(new EventsDrawnFutureEvent(
                        eventId,
                        null,
                        null,
                        null,
                        "Stalled Event",
                        List.of(),
                        io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CarryOverState
                                .STALLED)));

        applier.applyEventsDrawn(payload);

        var captor = ArgumentCaptor.forClass(GameActiveEvent.class);
        then(gameActiveEvents).should().save(eq(gameId), captor.capture());
        assertThat(captor.getValue())
                .extracting(GameActiveEvent::eventId, GameActiveEvent::carryOverState)
                .containsExactly(eventId, CarryOverState.STALLED);
    }

    @Test
    void applyEventsDrawn_givesEachEventItsPayloadPositionAsRevealIndex() {
        var resolved = UUID.randomUUID();
        var carried = UUID.randomUUID();
        var fresh = UUID.randomUUID();
        given(gameActiveEvents.isResolved(gameId, resolved)).willReturn(true);
        var payload = new EventsDrawnPayload(
                gameId,
                2,
                List.of(
                        drawn(
                                resolved,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CarryOverState
                                        .FRESH),
                        drawn(
                                carried,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CarryOverState
                                        .CASCADED),
                        drawn(
                                fresh,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CarryOverState
                                        .FRESH)));

        applier.applyEventsDrawn(payload);

        var captor = ArgumentCaptor.forClass(GameActiveEvent.class);
        then(gameActiveEvents).should(times(2)).save(eq(gameId), captor.capture());
        assertThat(captor.getAllValues())
                .extracting(GameActiveEvent::eventId, GameActiveEvent::revealIndex, GameActiveEvent::carryOverState)
                .containsExactly(tuple(carried, 1, CarryOverState.CASCADED), tuple(fresh, 2, CarryOverState.FRESH));
    }

    private static EventsDrawnFutureEvent drawn(
            UUID eventId, io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CarryOverState state) {
        return new EventsDrawnFutureEvent(
                eventId,
                null,
                null,
                null,
                "Event",
                List.of(new EventsDrawnOutcome(UUID.randomUUID(), null, "desc", 50)),
                state);
    }

    @Test
    void applyHandDealt_keepsFinalHandAndRecordsPendingSelection() {
        var playerId = UUID.randomUUID();
        var eraOneCard = new HandCard(UUID.randomUUID(), "SCAN");
        var eraTwoCardId = UUID.randomUUID();
        var expiresAt = Instant.parse("2026-08-15T00:00:00Z");
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of(eraOneCard))));

        applier.applyHandDealt(new HandDealtPayload(
                gameId,
                2,
                playerId,
                expiresAt,
                List.of(new HandDealtCardInstance(eraTwoCardId, CardType.PUSH, CardGrade.III, 1))));

        var captor = ArgumentCaptor.forClass(PlayerGameState.class);
        then(playerGameStates).should().save(captor.capture());
        assertThat(captor.getValue().myHand()).containsExactly(eraOneCard);
        assertThat(captor.getValue().pendingHandSelection())
                .isEqualTo(new PendingHandSelection(
                        List.of(new PendingHandCard(eraTwoCardId, "PUSH", "III", 1)), expiresAt));
    }

    @Test
    void applyHandDealt_arrivesBeforeGameStarted_createsRowRatherThanDropping() {
        var playerId = UUID.randomUUID();
        var cardId = UUID.randomUUID();
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());

        applier.applyHandDealt(new HandDealtPayload(
                gameId,
                1,
                playerId,
                Instant.parse("2026-08-15T00:00:00Z"),
                List.of(new HandDealtCardInstance(cardId, CardType.PUSH, CardGrade.II, 1))));

        then(playerGameStates)
                .should()
                .save(new PlayerGameState(
                        gameId,
                        playerId,
                        null,
                        List.of(),
                        new PendingHandSelection(
                                List.of(new PendingHandCard(cardId, "PUSH", "II", 1)),
                                Instant.parse("2026-08-15T00:00:00Z"))));
    }

    @Test
    void applyHandSelected_replacesPendingPoolWithFinalGradedHand() {
        var playerId = UUID.randomUUID();
        var selectedCardId = UUID.randomUUID();
        var pending = new PendingHandSelection(
                List.of(new PendingHandCard(selectedCardId, "PUSH", "III", 1)), Instant.parse("2026-08-15T00:00:00Z"));
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of(), pending)));
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ERA_START)));

        applier.applyHandSelected(new HandSelectedPayload(
                gameId,
                1,
                playerId,
                HandSelectionOrigin.PLAYER,
                List.of(new HandDealtCardInstance(selectedCardId, CardType.PUSH, CardGrade.III, 1))));

        then(playerGameStates)
                .should()
                .save(new PlayerGameState(
                        gameId, playerId, "ERASERS", List.of(new HandCard(selectedCardId, "PUSH", "III")), null));
    }

    @Test
    void applyPlayerDisconnected_setsIsConnectedFalse() {
        var playerId = UUID.randomUUID();
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new GamePlayer(playerId, 5, true, null)));

        applier.applyPlayerDisconnected(new PlayerDisconnectedPayload(gameId, playerId));

        then(gamePlayers).should().save(gameId, new GamePlayer(playerId, 5, false, null));
    }

    @Test
    void applyPlayerDisconnected_arrivesBeforeGameStarted_createsRowRatherThanDropping() {
        var playerId = UUID.randomUUID();
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());

        applier.applyPlayerDisconnected(new PlayerDisconnectedPayload(gameId, playerId));

        then(gamePlayers).should().save(gameId, new GamePlayer(playerId, 0, false, null));
    }

    @Test
    void applyEraEnded_setsPhaseAndClearsActiveEvents() {
        applier.applyEraEnded(new EraEndedPayload(gameId, 1, 0, 2));

        then(gameProjections).should().save(new GameProjection(gameId, 1, Phase.ERA_END));
        then(revealedProbabilityIntel).should().deleteByGameIdAndEraNumber(gameId, 1);
        then(revealedInfluenceIntel).should().deleteByGameIdAndEraNumber(gameId, 1);
        then(revealedHandCardIntel).should().deleteByGameIdAndEraNumber(gameId, 1);
        then(foresightPreviews).should().deleteByGameIdAndEraNumber(gameId, 1);
        then(gameActiveEvents).should().deleteByGameId(gameId);
    }

    @Test
    void applyEraEnded_preservesCascadedEventsAcrossEras() {
        var cascaded = UUID.randomUUID();
        var existing = new GameProjection(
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
                List.of(cascaded),
                null);
        given(gameProjections.findByGameIdForUpdate(gameId)).willReturn(Optional.of(existing));

        applier.applyEraEnded(new EraEndedPayload(gameId, 1, 0, 2));

        var captor = ArgumentCaptor.forClass(GameProjection.class);
        then(gameProjections).should().save(captor.capture());
        assertThat(captor.getValue().phase()).isEqualTo(Phase.ERA_END);
        assertThat(captor.getValue().cascadedEventIds()).containsExactly(cascaded);
    }

    @Test
    void applyEraEnded_redeliveredForAnAlreadySupersededEra_isSkipped() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyEraEnded(new EraEndedPayload(gameId, 1, 0, 2));

        then(gameProjections).should(never()).save(any());
        then(revealedProbabilityIntel).should(never()).deleteByGameIdAndEraNumber(any(), anyInt());
        then(revealedInfluenceIntel).should(never()).deleteByGameIdAndEraNumber(any(), anyInt());
        then(revealedHandCardIntel).should(never()).deleteByGameIdAndEraNumber(any(), anyInt());
        then(foresightPreviews).should(never()).deleteByGameIdAndEraNumber(any(), anyInt());
        then(gameActiveEvents).should(never()).deleteByGameId(any());
    }

    @Test
    void applyEraEnded_afterGameAlreadyEnded_isSkipped() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.GAME_ENDED)));

        applier.applyEraEnded(new EraEndedPayload(gameId, 1, 0, 2));

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyProbabilityStateRevealed_beforeGameStarted_retainsPrivateIntelAgainstAnchor() {
        var viewerId = UUID.randomUUID();
        var eventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        var payload = new ProbabilityStateRevealedPayload(
                gameId,
                2,
                1,
                viewerId,
                eventId,
                List.of(new ProbabilityStateRevealedOutcomeState(outcomeId, 45, false, true)));

        applier.applyProbabilityStateRevealed(payload);

        then(revealedProbabilityIntel)
                .should()
                .upsertLatest(new RevealedProbabilityIntel(
                        gameId,
                        viewerId,
                        2,
                        eventId,
                        1,
                        List.of(new RevealedProbabilityOutcome(outcomeId, 45, false, true))));
    }

    @Test
    void applyProbabilityStateRevealed_forPriorEra_skipsIt() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyProbabilityStateRevealed(
                new ProbabilityStateRevealedPayload(gameId, 1, 2, UUID.randomUUID(), UUID.randomUUID(), List.of()));

        then(revealedProbabilityIntel).should(never()).upsertLatest(any());
    }

    @Test
    void applyProbabilityStateRevealed_afterEraEnd_skipsIt() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ERA_END)));

        applier.applyProbabilityStateRevealed(
                new ProbabilityStateRevealedPayload(gameId, 2, 2, UUID.randomUUID(), UUID.randomUUID(), List.of()));

        then(revealedProbabilityIntel).should(never()).upsertLatest(any());
    }

    @Test
    void applyInfluenceTraced_storesInfluencersForTheTracingViewer() {
        var viewerId = UUID.randomUUID();
        var targetEventId = UUID.randomUUID();
        var influencerOne = UUID.randomUUID();
        var influencerTwo = UUID.randomUUID();

        applier.applyInfluenceTraced(new InfluenceTracedPayload(
                gameId, 1, 2, viewerId, targetEventId, List.of(influencerOne, influencerTwo), List.of()));

        then(revealedInfluenceIntel)
                .should()
                .upsertLatest(new RevealedInfluenceIntel(
                        gameId, viewerId, 1, targetEventId, 2, List.of(influencerOne, influencerTwo)));
    }

    @Test
    void applyInfluenceTraced_emptyInfluencerSetIsStoredNotDropped() {
        var viewerId = UUID.randomUUID();
        var targetEventId = UUID.randomUUID();

        applier.applyInfluenceTraced(
                new InfluenceTracedPayload(gameId, 1, 2, viewerId, targetEventId, List.of(), List.of()));

        then(revealedInfluenceIntel)
                .should()
                .upsertLatest(new RevealedInfluenceIntel(gameId, viewerId, 1, targetEventId, 2, List.of()));
    }

    @Test
    void applyInfluenceTraced_forPriorEra_skipsIt() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyInfluenceTraced(
                new InfluenceTracedPayload(gameId, 1, 2, UUID.randomUUID(), UUID.randomUUID(), List.of(), List.of()));

        then(revealedInfluenceIntel).should(never()).upsertLatest(any());
    }

    @Test
    void applyInfluenceTraced_afterEraEnd_skipsIt() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ERA_END)));

        applier.applyInfluenceTraced(
                new InfluenceTracedPayload(gameId, 2, 2, UUID.randomUUID(), UUID.randomUUID(), List.of(), List.of()));

        then(revealedInfluenceIntel).should(never()).upsertLatest(any());
    }

    @Test
    void applyHandCardIntercepted_storesCardsForTheInterceptingViewerOnly() {
        var viewerId = UUID.randomUUID();
        var targetPlayerId = UUID.randomUUID();
        var cardInstanceId = UUID.randomUUID();

        applier.applyHandCardIntercepted(new HandCardInterceptedPayload(
                gameId,
                1,
                2,
                viewerId,
                targetPlayerId,
                List.of(new InterceptedHandCard(
                        cardInstanceId,
                        io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardType.SWING,
                        io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardGrade.III))));

        then(revealedHandCardIntel)
                .should()
                .upsertLatest(new RevealedHandCardIntel(
                        gameId,
                        viewerId,
                        1,
                        targetPlayerId,
                        2,
                        List.of(new RevealedHandCard(cardInstanceId, "SWING", "III"))));
        then(playerGameStates).shouldHaveNoInteractions();
    }

    @Test
    void applyHandCardIntercepted_emptyRevealIsStoredNotDropped() {
        var viewerId = UUID.randomUUID();
        var targetPlayerId = UUID.randomUUID();

        applier.applyHandCardIntercepted(
                new HandCardInterceptedPayload(gameId, 1, 1, viewerId, targetPlayerId, List.of()));

        then(revealedHandCardIntel)
                .should()
                .upsertLatest(new RevealedHandCardIntel(gameId, viewerId, 1, targetPlayerId, 1, List.of()));
    }

    @Test
    void applyHandCardIntercepted_forPriorEra_skipsIt() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyHandCardIntercepted(
                new HandCardInterceptedPayload(gameId, 1, 2, UUID.randomUUID(), UUID.randomUUID(), List.of()));

        then(revealedHandCardIntel).should(never()).upsertLatest(any());
    }

    @Test
    void applyHandCardIntercepted_afterEraEnd_skipsIt() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ERA_END)));

        applier.applyHandCardIntercepted(
                new HandCardInterceptedPayload(gameId, 2, 2, UUID.randomUUID(), UUID.randomUUID(), List.of()));

        then(revealedHandCardIntel).should(never()).upsertLatest(any());
    }

    @Test
    void applyForesightRevealed_storesTheDeckOrderedPreviewForTheForetellingViewerOnly() {
        var viewerId = UUID.randomUUID();
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var outcome = UUID.randomUUID();

        applier.applyForesightRevealed(new ForesightRevealedPayload(
                gameId,
                1,
                viewerId,
                2,
                List.of(
                        new ForesightRevealedEvent(
                                first, "Collapse", List.of(new ForesightRevealedOutcome(outcome, null, "Falls", 60))),
                        new ForesightRevealedEvent(second, "Rise", List.of())),
                null));

        then(foresightPreviews)
                .should()
                .upsert(new ForesightPreview(
                        gameId,
                        viewerId,
                        1,
                        2,
                        List.of(
                                new ForesightPreviewEvent(
                                        first, "Collapse", List.of(new ForesightPreviewOutcome(outcome, "Falls", 60))),
                                new ForesightPreviewEvent(second, "Rise", List.of())),
                        null));
        then(playerGameStates).shouldHaveNoInteractions();
    }

    @Test
    void applyForesightRevealed_finalEraEmptyPreviewKeepsItsReason() {
        var viewerId = UUID.randomUUID();

        applier.applyForesightRevealed(new ForesightRevealedPayload(gameId, 3, viewerId, 4, List.of(), "FINAL_ERA"));

        then(foresightPreviews).should().upsert(new ForesightPreview(gameId, viewerId, 3, 4, List.of(), "FINAL_ERA"));
    }

    @Test
    void applyForesightRevealed_forPriorEra_skipsIt() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyForesightRevealed(new ForesightRevealedPayload(gameId, 1, UUID.randomUUID(), 2, List.of(), null));

        then(foresightPreviews).should(never()).upsert(any());
    }

    @Test
    void applyForesightRevealed_afterGameEnd_skipsIt() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 3, Phase.GAME_ENDED)));

        applier.applyForesightRevealed(
                new ForesightRevealedPayload(gameId, 3, UUID.randomUUID(), 4, List.of(), "FINAL_ERA"));

        then(foresightPreviews).should(never()).upsert(any());
    }

    @Test
    void applyGameEnded_preservesEraNumberAndUpdatesScores() {
        var playerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 3, Phase.RESOLUTION)));
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new GamePlayer(playerId, 10, true, "ERASERS")));

        applier.applyGameEnded(new GameEndedPayload(
                gameId,
                "WIN_CONDITION_MET",
                List.of(new GameEndedPlayerScoreResult(playerId, Faction.ERASERS, 20, null, null))));

        then(gameProjections).should().save(new GameProjection(gameId, 3, Phase.GAME_ENDED));
        then(gamePlayers).should().save(gameId, new GamePlayer(playerId, 20, true, "ERASERS"));
        then(revealedProbabilityIntel).should().deleteByGameId(gameId);
        then(revealedInfluenceIntel).should().deleteByGameId(gameId);
        then(revealedHandCardIntel).should().deleteByGameId(gameId);
        then(foresightPreviews).should().deleteByGameId(gameId);
        then(gameActiveEvents).should().deleteByGameId(gameId);
        then(gameChains).should().deleteByGameId(gameId);
    }

    @Test
    void applyGameEnded_withLaggingProjection_clearsIntelFromAllErasNotJustTheKnownOne() {
        // An out-of-order future-era reveal can be persisted while the projection still
        // lags on an earlier era; the terminal clear must not orphan that row.
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applyGameEnded(new GameEndedPayload(gameId, "WIN_CONDITION_MET", List.of()));

        then(gameProjections).should().save(new GameProjection(gameId, 1, Phase.GAME_ENDED));
        then(revealedProbabilityIntel).should().deleteByGameId(gameId);
        then(revealedInfluenceIntel).should().deleteByGameId(gameId);
        then(revealedHandCardIntel).should().deleteByGameId(gameId);
        then(gameChains).should().deleteByGameId(gameId);
        then(specialAvailabilities).should().deleteByGameId(gameId);
        then(revealedProbabilityIntel).should(never()).deleteByGameIdAndEraNumber(any(), anyInt());
        then(revealedInfluenceIntel).should(never()).deleteByGameIdAndEraNumber(any(), anyInt());
        then(revealedHandCardIntel).should(never()).deleteByGameIdAndEraNumber(any(), anyInt());
    }

    @Test
    void applyGameEnded_preservesCascadedEventsAsATerminalGameFact() {
        var cascaded = UUID.randomUUID();
        var existing = new GameProjection(
                gameId,
                3,
                Phase.RESOLUTION,
                List.of(),
                null,
                null,
                null,
                null,
                0,
                null,
                List.of(),
                List.of(cascaded),
                null);
        given(gameProjections.findByGameIdForUpdate(gameId)).willReturn(Optional.of(existing));

        applier.applyGameEnded(new GameEndedPayload(gameId, "WIN_CONDITION_MET", List.of()));

        var captor = ArgumentCaptor.forClass(GameProjection.class);
        then(gameProjections).should().save(captor.capture());
        assertThat(captor.getValue().phase()).isEqualTo(Phase.GAME_ENDED);
        assertThat(captor.getValue().cascadedEventIds()).containsExactly(cascaded);
    }

    @Test
    void applyGameEnded_alreadyApplied_isSkipped() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 3, Phase.GAME_ENDED)));

        applier.applyGameEnded(new GameEndedPayload(gameId, "WIN_CONDITION_MET", List.of()));

        then(gameProjections).should(never()).save(any());
        then(revealedProbabilityIntel).should(never()).deleteByGameId(any());
        then(revealedInfluenceIntel).should(never()).deleteByGameId(any());
        then(revealedHandCardIntel).should(never()).deleteByGameId(any());
        then(gameActiveEvents).should(never()).deleteByGameId(any());
        then(gameChains).should(never()).deleteByGameId(any());
    }

    @Test
    void settledReplayClearsOnlyOnceAndAdvancesGameFreshnessWithTheWrite() {
        var chain = UUID.randomUUID();
        var target = new OutcomeTarget(UUID.randomUUID(), UUID.randomUUID());
        var state = new PublicChainState(8, chain, PublicChainStatus.ACTIVE, 0, List.of(), target);
        var input = new ChainLinkThreadedPayload(
                state, gameId, 2, chain, UUID.randomUUID(), target.eventId(), target.outcomeId());
        var pending = new GameChain(
                gameId,
                chain,
                ChainStatus.ACTIVE,
                0,
                new GameChain.PendingLink(target.eventId(), target.outcomeId(), 2),
                List.of(),
                8L);
        var cleared = pending.withPendingLink(null);
        var game = new GameProjection(gameId, 3, Phase.ACTION_ROUND_1);
        given(gameProjections.findByGameIdForUpdate(gameId)).willReturn(Optional.of(game));
        given(gameChains.findByGameId(gameId)).willReturn(Optional.of(pending), Optional.of(cleared));
        applier.applyChainLinkThreaded(input);
        applier.applyChainLinkThreaded(input);
        then(gameChains).should().save(gameId, cleared);
        then(gameProjections).should().save(game);
    }

    @Test
    void pastThreadRestoresHistoryWithoutReopeningItsTarget() {
        var chain = UUID.randomUUID();
        var confirmed = UUID.randomUUID();
        var target = new OutcomeTarget(UUID.randomUUID(), UUID.randomUUID());
        var state = new PublicChainState(8, chain, PublicChainStatus.ACTIVE, 1, List.of(confirmed), target);
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 3, Phase.ACTION_ROUND_1)));
        var restored = new GameChain(gameId, chain, ChainStatus.ACTIVE, 1, null, List.of(confirmed), 8L);
        given(gameChains.findByGameId(gameId)).willReturn(Optional.empty(), Optional.of(restored));
        var player = UUID.randomUUID();
        applier.applyChainLinkThreaded(
                new ChainLinkThreadedPayload(state, gameId, 2, chain, player, target.eventId(), target.outcomeId()));
        then(gameChains).should().save(gameId, restored);
        var invalidated = new PublicChainState(9, chain, PublicChainStatus.ACTIVE, 1, List.of(confirmed), null);
        applier.applyChainLinkInvalidated(new ChainLinkInvalidatedPayload(
                invalidated, gameId, 2, chain, player, target.eventId(), target.outcomeId(), 1, null));
        then(gameChains)
                .should()
                .save(gameId, new GameChain(gameId, chain, ChainStatus.ACTIVE, 1, null, List.of(confirmed), 9L));
    }

    @Test
    void legacyThreadAppliesUntilFirstSnapshotAndStaysIgnoredAfterReload() {
        var chain = UUID.randomUUID();
        var player = UUID.randomUUID();
        var target = new GameChain.PendingLink(UUID.randomUUID(), UUID.randomUUID(), 1);
        var legacy = new GameChain(gameId, chain, ChainStatus.ACTIVE, 0);
        var cleared = new GameChain(gameId, chain, ChainStatus.ACTIVE, 0, null, List.of(), 1L);
        var json = JsonMapper.builder().build();
        var restored = json.readValue(json.writeValueAsBytes(cleared), GameChain.class);
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(legacy), Optional.of(legacy.withPendingLink(target)), Optional.of(restored));
        var thread = new ChainLinkThreadedPayload(null, gameId, 1, chain, player, target.eventId(), target.outcomeId());
        var snapshot = new PublicChainState(1, chain, PublicChainStatus.ACTIVE, 0, List.of(), null);
        var clear = new ChainLinkInvalidatedPayload(
                snapshot, gameId, 1, chain, player, target.eventId(), target.outcomeId(), 0, null);
        applier.applyChainLinkThreaded(thread);
        applier.applyChainLinkInvalidated(clear);
        applier.applyChainLinkThreaded(thread);
        applier.applyChainLinkInvalidated(clear);
        var saved = ArgumentCaptor.forClass(GameChain.class);
        then(gameChains).should(times(2)).save(eq(gameId), saved.capture());
        assertThat(saved.getAllValues()).containsExactly(legacy.withPendingLink(target), cleared);
    }

    @Test
    void terminalSnapshotsCannotMasqueradeAsInvalidations() {
        var chain = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION)));
        for (var status : List.of(PublicChainStatus.COMPLETED, PublicChainStatus.BROKEN)) {
            var state = new PublicChainState(1, chain, status, 0, List.of(), null);
            var input = new ChainLinkInvalidatedPayload(
                    state, gameId, 1, chain, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 0, null);
            assertThatThrownBy(() -> applier.applyChainLinkInvalidated(input))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void terminalSnapshotsRecoverWithoutPredecessorsAndConflictsDoNotOverwrite() {
        var chain = UUID.randomUUID();
        var id = UUID.randomUUID();
        var actor = UUID.randomUUID();
        var completed = new PublicChainState(4, chain, PublicChainStatus.COMPLETED, 1, List.of(id), null);
        var saved = new GameChain(gameId, chain, ChainStatus.COMPLETED, 1, null, List.of(id), 4L);
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION)));
        given(gameChains.findByGameId(gameId)).willReturn(Optional.empty(), Optional.of(saved));
        var input = new ChainCompletedPayload(
                completed, gameId, 1, chain, actor, List.of(new ChainCompletedChainLink(id, UUID.randomUUID(), 1)));
        applier.applyChainCompleted(input);
        applier.applyChainCompleted(input);
        var conflict = new ChainBrokenPayload(
                new PublicChainState(4, chain, PublicChainStatus.BROKEN, 1, List.of(id), null),
                gameId,
                1,
                chain,
                actor,
                UUID.randomUUID(),
                1);
        assertThatThrownBy(() -> applier.applyChainBroken(conflict)).isInstanceOf(IllegalArgumentException.class);
        then(gameChains).should().save(gameId, saved);
        var replacement = UUID.randomUUID();
        var broken = new ChainBrokenPayload(
                new PublicChainState(6, replacement, PublicChainStatus.BROKEN, 0, List.of(), null),
                gameId,
                1,
                replacement,
                actor,
                UUID.randomUUID(),
                0);
        applier.applyChainBroken(broken);
        then(gameChains)
                .should()
                .save(gameId, new GameChain(gameId, replacement, ChainStatus.BROKEN, 0, null, List.of(), 6L));
    }

    @Test
    void endedGameIgnoresRevisionedState() {
        var chain = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.GAME_ENDED)));
        applier.applyChainBroken(new ChainBrokenPayload(
                new PublicChainState(7, chain, PublicChainStatus.BROKEN, 0, List.of(), null),
                gameId,
                1,
                chain,
                UUID.randomUUID(),
                UUID.randomUUID(),
                0));
        then(gameChains).shouldHaveNoInteractions();
    }

    @Test
    void replacementWinsOverLateCompletionBrokenAndLegacyFacts() {
        var previous = UUID.randomUUID();
        var current = UUID.randomUUID();
        var actor = UUID.randomUUID();
        var id = UUID.randomUUID();
        var target = new OutcomeTarget(id, UUID.randomUUID());
        var latest = new PublicChainState(8, current, PublicChainStatus.ACTIVE, 0, List.of(), target);
        var saved = new GameChain(
                gameId,
                current,
                ChainStatus.ACTIVE,
                0,
                new GameChain.PendingLink(id, target.outcomeId(), 1),
                List.of(),
                8L);
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId)).willReturn(Optional.empty(), Optional.of(saved));
        var thread = new ChainLinkThreadedPayload(latest, gameId, 1, current, actor, id, target.outcomeId());
        applier.applyChainLinkThreaded(thread);
        applier.applyChainLinkThreaded(thread);
        applier.applyChainCompleted(new ChainCompletedPayload(
                new PublicChainState(7, previous, PublicChainStatus.COMPLETED, 1, List.of(id), null),
                gameId,
                1,
                previous,
                actor,
                List.of(new ChainCompletedChainLink(id, target.outcomeId(), 1))));
        applier.applyChainBroken(new ChainBrokenPayload(
                new PublicChainState(6, previous, PublicChainStatus.BROKEN, 1, List.of(id), null),
                gameId,
                1,
                previous,
                actor,
                UUID.randomUUID(),
                1));
        applier.applyChainLinkAdded(
                new ChainLinkAddedPayload(null, gameId, previous, actor, id, target.outcomeId(), 1, null, 1));
        then(gameChains).should().save(gameId, saved);
        then(gameProjections).should().save(any());
        then(gameChains).should(times(5)).findByGameId(gameId);
        then(gameChains).shouldHaveNoMoreInteractions();
    }

    @Test
    void snapshotsRestoreMissingPredecessorsAndClearPendingLinks() {
        var chain = UUID.randomUUID();
        var actor = UUID.randomUUID();
        var id = UUID.randomUUID();
        var target = new OutcomeTarget(UUID.randomUUID(), UUID.randomUUID());
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        var confirmed = new PublicChainState(3, chain, PublicChainStatus.ACTIVE, 1, List.of(id), null);
        applier.applyChainLinkAdded(
                new ChainLinkAddedPayload(confirmed, gameId, chain, actor, id, UUID.randomUUID(), 1, null, 1));
        var moved = new PublicChainState(4, chain, PublicChainStatus.ACTIVE, 1, List.of(id), target);
        applier.applyChainReAnchored(new ChainReAnchoredPayload(
                moved,
                gameId,
                1,
                chain,
                actor,
                UUID.randomUUID(),
                UUID.randomUUID(),
                target.eventId(),
                target.outcomeId(),
                1));
        var cleared = new PublicChainState(5, chain, PublicChainStatus.ACTIVE, 1, List.of(id), null);
        applier.applyChainLinkInvalidated(new ChainLinkInvalidatedPayload(
                cleared, gameId, 1, chain, actor, target.eventId(), target.outcomeId(), 1, null));
        then(gameChains)
                .should()
                .save(gameId, new GameChain(gameId, chain, ChainStatus.ACTIVE, 1, null, List.of(id), 3L));
        then(gameChains)
                .should()
                .save(
                        gameId,
                        new GameChain(
                                gameId,
                                chain,
                                ChainStatus.ACTIVE,
                                1,
                                new GameChain.PendingLink(target.eventId(), target.outcomeId(), 1),
                                List.of(id),
                                4L));
        then(gameChains)
                .should()
                .save(gameId, new GameChain(gameId, chain, ChainStatus.ACTIVE, 1, null, List.of(id), 5L));
    }

    @Test
    void applyChainLinkAdded_noExistingChain_startsANewActiveChain() {
        var chainId = UUID.randomUUID();
        var playerId = UUID.randomUUID();
        var linkedEventId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId)).willReturn(Optional.empty());

        applier.applyChainLinkAdded(new ChainLinkAddedPayload(
                null, gameId, chainId, playerId, linkedEventId, UUID.randomUUID(), 1, null, 1));

        then(gameChains)
                .should()
                .save(gameId, new GameChain(gameId, chainId, ChainStatus.ACTIVE, 1, List.of(linkedEventId)));
    }

    @Test
    void applyChainLinkAdded_growsAnExistingActiveChain() {
        var chainId = UUID.randomUUID();
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 1, List.of(firstEventId))));

        applier.applyChainLinkAdded(new ChainLinkAddedPayload(
                null, gameId, chainId, UUID.randomUUID(), secondEventId, UUID.randomUUID(), 2, firstEventId, 1));

        then(gameChains)
                .should()
                .save(
                        gameId,
                        new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2, List.of(firstEventId, secondEventId)));
    }

    @Test
    void applyChainLinkAdded_redeliveredForTheSameEvent_changesNothing() {
        var chainId = UUID.randomUUID();
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(
                        new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2, List.of(firstEventId, secondEventId))));

        applier.applyChainLinkAdded(new ChainLinkAddedPayload(
                null, gameId, chainId, UUID.randomUUID(), secondEventId, UUID.randomUUID(), 2, firstEventId, 1));

        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainLinkThreaded_onAnActiveChain_storesThePendingLink() {
        var chainId = UUID.randomUUID();
        var eventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2)));

        applier.applyChainLinkThreaded(
                new ChainLinkThreadedPayload(null, gameId, 3, chainId, UUID.randomUUID(), eventId, outcomeId));

        then(gameChains)
                .should()
                .save(
                        gameId,
                        new GameChain(
                                gameId,
                                chainId,
                                ChainStatus.ACTIVE,
                                2,
                                new GameChain.PendingLink(eventId, outcomeId, 3)));
    }

    @Test
    void applyChainLinkThreaded_withoutATrackedChain_changesNothing() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId)).willReturn(Optional.empty());

        applier.applyChainLinkThreaded(new ChainLinkThreadedPayload(
                null, gameId, 1, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));

        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainLinkThreaded_forAPastEra_isSkipped() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 4, Phase.ACTION_ROUND_1)));

        applier.applyChainLinkThreaded(new ChainLinkThreadedPayload(
                null, gameId, 3, chainId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));

        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainLinkThreaded_forAResolvedChain_changesNothing() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.BROKEN, 2)));

        applier.applyChainLinkThreaded(new ChainLinkThreadedPayload(
                null, gameId, 4, chainId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));

        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainLinkInvalidated_clearsThePendingLinkAndKeepsLengthAndStatus() {
        var chainId = UUID.randomUUID();
        var link = new GameChain.PendingLink(UUID.randomUUID(), UUID.randomUUID());
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2, link)));

        applier.applyChainLinkInvalidated(new ChainLinkInvalidatedPayload(
                null, gameId, 3, chainId, UUID.randomUUID(), link.eventId(), link.outcomeId(), 2, null));

        then(gameChains).should().save(gameId, new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2));
    }

    @Test
    void applyChainLinkInvalidated_forAnEarlierLink_keepsTheCurrentPendingLink() {
        var chainId = UUID.randomUUID();
        var current = new GameChain.PendingLink(UUID.randomUUID(), UUID.randomUUID());
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2, current)));

        applier.applyChainLinkInvalidated(new ChainLinkInvalidatedPayload(
                null, gameId, 3, chainId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 2, null));

        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void legacyReAnchorFromAnExpiredEraCannotReplaceTheCurrentTarget() {
        var chainId = UUID.randomUUID();
        var pending = new GameChain.PendingLink(UUID.randomUUID(), UUID.randomUUID(), 2);
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 1, pending)));
        applier.applyChainReAnchored(new ChainReAnchoredPayload(
                null,
                gameId,
                1,
                chainId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                1));
        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainReAnchored_movesThePendingLinkToTheNewOutcome() {
        var chainId = UUID.randomUUID();
        var newEvent = UUID.randomUUID();
        var newOutcome = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2)));

        applier.applyChainReAnchored(new ChainReAnchoredPayload(
                null,
                gameId,
                3,
                chainId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                newEvent,
                newOutcome,
                2));

        then(gameChains)
                .should()
                .save(
                        gameId,
                        new GameChain(
                                gameId,
                                chainId,
                                ChainStatus.ACTIVE,
                                2,
                                new GameChain.PendingLink(newEvent, newOutcome, 3)));
    }

    @Test
    void applyChainLinkAdded_staleLowerLength_isSkipped() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2)));

        applier.applyChainLinkAdded(new ChainLinkAddedPayload(
                null,
                gameId,
                chainId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                2,
                UUID.randomUUID(),
                1));

        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainLinkAdded_forAlreadyResolvedChain_isSkipped() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.BROKEN, 2)));

        applier.applyChainLinkAdded(new ChainLinkAddedPayload(
                null,
                gameId,
                chainId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                3,
                UUID.randomUUID(),
                1));

        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainLinkAdded_forADifferentChainId_replacesTheResolvedChain() {
        var oldChainId = UUID.randomUUID();
        var newChainId = UUID.randomUUID();
        var linkedEventId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(
                        gameId, oldChainId, ChainStatus.COMPLETED, 3, List.of(UUID.randomUUID(), UUID.randomUUID()))));

        applier.applyChainLinkAdded(new ChainLinkAddedPayload(
                null, gameId, newChainId, UUID.randomUUID(), linkedEventId, UUID.randomUUID(), 1, null, 1));

        then(gameChains)
                .should()
                .save(gameId, new GameChain(gameId, newChainId, ChainStatus.ACTIVE, 1, List.of(linkedEventId)));
    }

    @Test
    void applyChainLinkAdded_gameAlreadyEnded_isSkipped() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.GAME_ENDED)));

        applier.applyChainLinkAdded(new ChainLinkAddedPayload(
                null, gameId, chainId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 1, null, 1));

        then(gameChains).should(never()).findByGameId(any());
        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainCompleted_setsCompletedStatusWithLinkCount() {
        var chainId = UUID.randomUUID();
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        var thirdEventId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2)));

        applier.applyChainCompleted(new ChainCompletedPayload(
                null,
                gameId,
                1,
                chainId,
                UUID.randomUUID(),
                List.of(
                        new ChainCompletedChainLink(firstEventId, UUID.randomUUID(), 1),
                        new ChainCompletedChainLink(secondEventId, UUID.randomUUID(), 1),
                        new ChainCompletedChainLink(thirdEventId, UUID.randomUUID(), 1))));

        then(gameChains)
                .should()
                .save(
                        gameId,
                        new GameChain(
                                gameId,
                                chainId,
                                ChainStatus.COMPLETED,
                                3,
                                List.of(firstEventId, secondEventId, thirdEventId)));
    }

    @Test
    void applyChainCompleted_forAlreadyResolvedChain_isSkipped() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.BROKEN, 2)));

        applier.applyChainCompleted(new ChainCompletedPayload(null, gameId, 1, chainId, UUID.randomUUID(), List.of()));

        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainCompleted_gameAlreadyEnded_isSkipped() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.GAME_ENDED)));

        applier.applyChainCompleted(new ChainCompletedPayload(null, gameId, 1, chainId, UUID.randomUUID(), List.of()));

        then(gameChains).should(never()).findByGameId(any());
        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainBroken_setsBrokenStatusWithLengthAtBreak() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2)));

        applier.applyChainBroken(
                new ChainBrokenPayload(null, gameId, 1, chainId, UUID.randomUUID(), UUID.randomUUID(), 2));

        then(gameChains).should().save(gameId, new GameChain(gameId, chainId, ChainStatus.BROKEN, 2));
    }

    @Test
    void applyChainBroken_keepsTheConfirmedLinkEventsOfTheHeldLinks() {
        var chainId = UUID.randomUUID();
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(
                        new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2, List.of(firstEventId, secondEventId))));

        applier.applyChainBroken(
                new ChainBrokenPayload(null, gameId, 1, chainId, UUID.randomUUID(), UUID.randomUUID(), 2));

        then(gameChains)
                .should()
                .save(
                        gameId,
                        new GameChain(gameId, chainId, ChainStatus.BROKEN, 2, List.of(firstEventId, secondEventId)));
    }

    @Test
    void applyChainBroken_forAlreadyResolvedChain_isSkipped() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.COMPLETED, 3)));

        applier.applyChainBroken(
                new ChainBrokenPayload(null, gameId, 1, chainId, UUID.randomUUID(), UUID.randomUUID(), 3));

        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainBroken_gameAlreadyEnded_isSkipped() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.GAME_ENDED)));

        applier.applyChainBroken(
                new ChainBrokenPayload(null, gameId, 1, chainId, UUID.randomUUID(), UUID.randomUUID(), 3));

        then(gameChains).should(never()).findByGameId(any());
        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainReAnchored_activeChain_keepsLengthAndStaysActive() {
        var chainId = UUID.randomUUID();
        var newEvent = UUID.randomUUID();
        var newOutcome = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2)));

        applier.applyChainReAnchored(new ChainReAnchoredPayload(
                null,
                gameId,
                1,
                chainId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                newEvent,
                newOutcome,
                2));

        then(gameChains)
                .should()
                .save(
                        gameId,
                        new GameChain(
                                gameId,
                                chainId,
                                ChainStatus.ACTIVE,
                                2,
                                new GameChain.PendingLink(newEvent, newOutcome, 1)));
    }

    @Test
    void applyChainReAnchored_forAlreadyResolvedChain_isSkipped() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.BROKEN, 2)));

        applier.applyChainReAnchored(new ChainReAnchoredPayload(
                null,
                gameId,
                1,
                chainId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                2));

        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainReAnchored_gameAlreadyEnded_isSkipped() {
        var chainId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.GAME_ENDED)));

        applier.applyChainReAnchored(new ChainReAnchoredPayload(
                null,
                gameId,
                1,
                chainId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                2));

        then(gameChains).should(never()).findByGameId(any());
        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainReAnchored_keepsTheConfirmedLinkEventsOfTheHeldLinks() {
        var chainId = UUID.randomUUID();
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        var newEvent = UUID.randomUUID();
        var newOutcome = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(
                        new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2, List.of(firstEventId, secondEventId))));

        applier.applyChainReAnchored(new ChainReAnchoredPayload(
                null,
                gameId,
                1,
                chainId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                newEvent,
                newOutcome,
                2));

        then(gameChains)
                .should()
                .save(
                        gameId,
                        new GameChain(
                                gameId,
                                chainId,
                                ChainStatus.ACTIVE,
                                2,
                                new GameChain.PendingLink(newEvent, newOutcome, 1),
                                List.of(firstEventId, secondEventId)));
    }

    @Test
    void applyChainReAnchored_shorterThanTrackedLength_leavesChainUnchanged() {
        var chainId = UUID.randomUUID();
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        var pending = new GameChain.PendingLink(UUID.randomUUID(), UUID.randomUUID());
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(
                        gameId, chainId, ChainStatus.ACTIVE, 2, pending, List.of(firstEventId, secondEventId))));

        applier.applyChainReAnchored(new ChainReAnchoredPayload(
                null,
                gameId,
                1,
                chainId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                1));

        then(gameChains).should(never()).save(any(), any());
    }

    @Test
    void applyChainLinkInvalidated_keepsTheConfirmedLinkEventsOfTheHeldLinks() {
        var chainId = UUID.randomUUID();
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        var link = new GameChain.PendingLink(UUID.randomUUID(), UUID.randomUUID());
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(
                        gameId, chainId, ChainStatus.ACTIVE, 2, link, List.of(firstEventId, secondEventId))));

        applier.applyChainLinkInvalidated(new ChainLinkInvalidatedPayload(
                null, gameId, 3, chainId, UUID.randomUUID(), link.eventId(), link.outcomeId(), 2, null));

        then(gameChains)
                .should()
                .save(
                        gameId,
                        new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2, List.of(firstEventId, secondEventId)));
    }

    @Test
    void applyFactionRevealed_updatesFactionForEachReveal() {
        var playerId = UUID.randomUUID();
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new GamePlayer(playerId, 5, true, null)));

        applier.applyFactionRevealed(new FactionRevealedPayload(
                gameId, List.of(new FactionRevealedPlayerFactionResult(playerId, Faction.WEAVERS))));

        then(gamePlayers).should().save(gameId, new GamePlayer(playerId, 5, true, "WEAVERS"));
    }

    @Test
    void applyResolutionStarted_setsPhase() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_3)));

        applier.applyResolutionStarted(new ResolutionStartedPayload(gameId, 1));

        then(gameProjections).should().save(new GameProjection(gameId, 1, Phase.RESOLUTION));
    }

    @Test
    void applyResolutionStarted_forPastEra_isSkipped() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyResolutionStarted(new ResolutionStartedPayload(gameId, 1));

        then(gameProjections).should(never()).save(any());
    }

    // A redelivered/duplicate ResolutionStarted arriving once paradox resolution has already begun for the
    // same era must not silently flip the phase back to RESOLUTION — that would desync it from the
    // still-non-empty pendingParadoxIds it was preserving.
    @Test
    void applyResolutionStarted_arrivingDuringParadoxResolution_doesNotRollPhaseBackward() {
        var paradoxId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(paradoxId))));

        applier.applyResolutionStarted(new ResolutionStartedPayload(gameId, 1));

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyActionRoundStarted_mapsRoundNumberToPhase() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applyActionRoundStarted(new ActionRoundStartedPayload(gameId, 1, 2, 45, List.of()), Instant.EPOCH);

        then(gameProjections)
                .should()
                .save(new GameProjection(
                        gameId,
                        1,
                        Phase.ACTION_ROUND_2,
                        List.of(),
                        null,
                        2,
                        Instant.EPOCH.plusSeconds(45),
                        null,
                        0,
                        null));
    }

    @Test
    void applyActionRoundStarted_arrivingAfterGameEnded_isSkipped() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.GAME_ENDED)));

        applier.applyActionRoundStarted(new ActionRoundStartedPayload(gameId, 2, 1, 45, List.of()), Instant.EPOCH);

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyActionRoundStarted_arrivingAfterResolutionStarted_doesNotRollPhaseBackward() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION)));

        applier.applyActionRoundStarted(new ActionRoundStartedPayload(gameId, 1, 1, 45, List.of()), Instant.EPOCH);

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyActionRoundStarted_unsupportedRoundNumber_throws() {
        var payload = new ActionRoundStartedPayload(gameId, 1, 4, 45, List.of());

        assertThatThrownBy(() -> applier.applyActionRoundStarted(payload, Instant.EPOCH))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void applyCardPlayed_removesPlayedMultiTargetCardFromHandWithoutPersistingTargets() {
        var playerId = UUID.randomUUID();
        var playedCard = new HandCard(UUID.randomUUID(), "SCAN");
        var otherCard = new HandCard(UUID.randomUUID(), "PUSH");
        var targetEventIds = List.of(UUID.randomUUID(), UUID.randomUUID());
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(
                        Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of(playedCard, otherCard))));
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_2)));

        applier.applyCardPlayed(new CardPlayedPayload(
                gameId,
                1,
                1,
                playerId,
                playedCard.cardInstanceId(),
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardType.SCAN,
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardGrade.II,
                null,
                targetEventIds,
                null,
                null,
                null,
                null,
                null));

        var captor = ArgumentCaptor.forClass(PlayerGameState.class);
        then(playerGameStates).should().save(captor.capture());
        assertThat(captor.getValue()).isEqualTo(new PlayerGameState(gameId, playerId, "ERASERS", List.of(otherCard)));
    }

    @Test
    void applyRoundSummaryPublished_replacesThePriorGameWideSummaryWithPublicFieldsOnly() {
        var playerId = UUID.randomUUID();
        var specialPlayerId = UUID.randomUUID();
        var skippedPlayerId = UUID.randomUUID();
        var previous = new LastRoundSummary(
                1, 1, List.of(new RoundActionSummary(playerId, "PROBABILITY_SHIFTER", "CARD", false)));
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_2, List.of(), previous)));
        var payload = new RoundSummaryPublishedPayload(
                gameId,
                1,
                2,
                List.of(
                        new io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActionSummary(
                                playerId, CardCategory.INFORMATION, ActionFamily.CARD, false),
                        new io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActionSummary(
                                specialPlayerId, null, ActionFamily.SPECIAL, false),
                        new io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActionSummary(
                                skippedPlayerId, null, null, true)));

        applier.applyRoundSummaryPublished(payload);

        then(gameProjections)
                .should()
                .save(new GameProjection(
                        gameId,
                        1,
                        Phase.ACTION_ROUND_2,
                        List.of(),
                        new LastRoundSummary(
                                1,
                                2,
                                List.of(
                                        new RoundActionSummary(playerId, "INFORMATION", "CARD", false),
                                        new RoundActionSummary(specialPlayerId, null, "SPECIAL", false),
                                        new RoundActionSummary(skippedPlayerId, null, null, true)))));
    }

    @Test
    void applyRoundSummaryPublished_doesNotReplaceANewerSummary() {
        var playerId = UUID.randomUUID();
        var current =
                new LastRoundSummary(2, 1, List.of(new RoundActionSummary(playerId, "INFORMATION", "CARD", false)));
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_2, List.of(), current)));

        applier.applyRoundSummaryPublished(new RoundSummaryPublishedPayload(
                gameId,
                1,
                3,
                List.of(new io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActionSummary(
                        playerId, CardCategory.PROBABILITY_SHIFTER, ActionFamily.CARD, false))));

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyRoundSummaryPublished_doesNotUpdateAnEndedGame() {
        var playerId = UUID.randomUUID();
        var current =
                new LastRoundSummary(1, 3, List.of(new RoundActionSummary(playerId, "INFORMATION", "CARD", false)));
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.GAME_ENDED, List.of(), current)));

        applier.applyRoundSummaryPublished(new RoundSummaryPublishedPayload(
                gameId,
                1,
                3,
                List.of(new io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActionSummary(
                        playerId, CardCategory.INFORMATION, ActionFamily.CARD, false))));

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyActionRoundStarted_preservesTheLastRoundSummary() {
        var summary = new LastRoundSummary(
                1, 1, List.of(new RoundActionSummary(UUID.randomUUID(), "INFORMATION", "CARD", false)));
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1, List.of(), summary)));

        applier.applyActionRoundStarted(new ActionRoundStartedPayload(gameId, 1, 2, 45, List.of()), Instant.EPOCH);

        then(gameProjections)
                .should()
                .save(new GameProjection(
                        gameId,
                        1,
                        Phase.ACTION_ROUND_2,
                        List.of(),
                        summary,
                        2,
                        Instant.EPOCH.plusSeconds(45),
                        null,
                        0,
                        null));
    }

    @Test
    void applyScoresUpdated_setsNewTotalPerUpdate() {
        var playerId = UUID.randomUUID();
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new GamePlayer(playerId, 4, true, "PROPHETS")));

        applier.applyScoresUpdated(new ScoresUpdatedPayload(
                gameId,
                1,
                List.of(new ScoreUpdate(
                        playerId,
                        io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.Faction.PROPHETS,
                        4,
                        "REASON",
                        null,
                        8))));

        then(gamePlayers).should().save(gameId, new GamePlayer(playerId, 8, true, "PROPHETS"));
    }

    @Test
    void applyOutcomeApplied_removesEventFromActiveEvents() {
        var eventId = UUID.randomUUID();

        applier.applyOutcomeApplied(
                new OutcomeAppliedPayload(gameId, 1, eventId, UUID.randomUUID(), List.of(), List.of()));

        then(gameActiveEvents).should().markResolved(gameId, eventId);
        then(gameActiveEvents).should().deleteByGameIdAndEventId(gameId, eventId);
    }

    @Test
    void applyEventsDrawn_arrivingAfterOutcomeAppliedOnTheOtherTopic_doesNotResurrectTheResolvedEvent() {
        var eventId = UUID.randomUUID();

        // Cross-topic reordering: timeline.events' OutcomeApplied is processed first.
        applier.applyOutcomeApplied(
                new OutcomeAppliedPayload(gameId, 1, eventId, UUID.randomUUID(), List.of(), List.of()));
        given(gameActiveEvents.isResolved(gameId, eventId)).willReturn(true);

        // The late game.events' EventsDrawn for the same event arrives afterward.
        applier.applyEventsDrawn(new EventsDrawnPayload(
                gameId,
                1,
                List.of(new EventsDrawnFutureEvent(
                        eventId,
                        null,
                        null,
                        null,
                        "Title",
                        List.of(),
                        io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CarryOverState.FRESH))));

        then(gameActiveEvents).should(never()).save(eq(gameId), any());
    }

    @Test
    void applyParadoxDetected_recordsEachParadoxDetailForItsEra() {
        var paradoxId = UUID.randomUUID();
        var eventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION)));

        applier.applyParadoxDetected(new ParadoxDetectedPayload(
                gameId,
                1,
                List.of(new ParadoxDetectedParadox(
                        paradoxId,
                        io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxType
                                .CHAIN_CONFLICT,
                        eventId,
                        List.of(outcomeId),
                        "Chain conflict"))));

        then(detectedParadoxes)
                .should()
                .saveIfAbsent(new DetectedParadox(
                        gameId, 1, paradoxId, ParadoxType.CHAIN_CONFLICT, eventId, List.of(outcomeId)));
    }

    @Test
    void applyParadoxDetected_forAnEndedEra_isSkipped() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ERA_END)));

        applier.applyParadoxDetected(new ParadoxDetectedPayload(
                gameId,
                1,
                List.of(new ParadoxDetectedParadox(
                        UUID.randomUUID(),
                        io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ParadoxType.DEAD_HEAT,
                        UUID.randomUUID(),
                        List.of(UUID.randomUUID()),
                        "Dead heat"))));

        then(detectedParadoxes).shouldHaveNoInteractions();
    }

    @Test
    void fullyResolvedOpeningAdvancesTheLastRoundAndClearsItsDeadline() {
        var id = UUID.randomUUID();
        var lastRound = new GameProjection(
                gameId, 1, Phase.ACTION_ROUND_3, List.of(), null, 3, Instant.EPOCH.plusSeconds(10), null, 0, null);
        given(gameProjections.findByGameIdForUpdate(gameId)).willReturn(Optional.of(lastRound));
        given(gameProjections.paradoxClosures(gameId))
                .willReturn(Optional.of(new ParadoxClosures().resolve(1, List.of(id))));
        applier.applyParadoxResolutionPhaseStarted(
                new ParadoxResolutionPhaseStartedPayload(gameId, 1, List.of(id), List.of(), 60), Instant.EPOCH);
        then(gameProjections).should().save(new GameProjection(gameId, 1, Phase.RESOLUTION));
    }

    @Test
    void completionAdvancesALaggingEraWithoutAnOpening() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ERA_END)));
        applier.applyEraResolutionCompleted(new EraResolutionCompletedPayload(gameId, 2, null, null, List.of()));
        then(gameProjections).should().save(new GameProjection(gameId, 2, Phase.RESOLUTION));
    }

    @Test
    void earlyResolutionCannotBeReopened() {
        var id = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION)));
        applier.applyParadoxResolved(new ParadoxResolvedPayload(gameId, 1, id, List.of()));
        var evidence = new ParadoxClosures().resolve(1, List.of(id));
        then(gameProjections).should().saveParadoxClosures(gameId, evidence);
        given(gameProjections.paradoxClosures(gameId)).willReturn(Optional.of(evidence));
        applier.applyParadoxResolutionPhaseStarted(
                new ParadoxResolutionPhaseStartedPayload(gameId, 1, List.of(id), List.of(), 60), Instant.EPOCH);
        then(gameProjections).should(never()).save(any());
    }

    @Test
    void completionWithoutEvaluationsClosesPhaseAndBlocksLateStarts() {
        var id = UUID.randomUUID();
        var closed = new GameProjection(gameId, 1, Phase.RESOLUTION);
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(
                        Optional.of(new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(id))),
                        Optional.of(closed));
        applier.applyEraResolutionCompleted(new EraResolutionCompletedPayload(gameId, 1, null, null, List.of()));
        var evidence = new ParadoxClosures().complete(1);
        then(gameProjections).should().saveParadoxClosures(gameId, evidence);
        given(gameProjections.paradoxClosures(gameId)).willReturn(Optional.of(evidence));
        applier.applyParadoxResolutionPhaseStarted(
                new ParadoxResolutionPhaseStartedPayload(gameId, 1, List.of(id), List.of(), 60), Instant.EPOCH);
        var saved = ArgumentCaptor.forClass(GameProjection.class);
        then(gameProjections).should().save(saved.capture());
        assertThat(saved.getValue()).isEqualTo(closed);
    }

    @Test
    void applyParadoxResolutionPhaseStarted_opensPhaseWithPendingParadoxIds() {
        var paradox1 = UUID.randomUUID();
        var paradox2 = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION)));

        applier.applyParadoxResolutionPhaseStarted(
                new ParadoxResolutionPhaseStartedPayload(gameId, 1, List.of(paradox1, paradox2), List.of(), 60),
                Instant.EPOCH);

        then(gameProjections)
                .should()
                .save(new GameProjection(
                        gameId,
                        1,
                        Phase.PARADOX_RESOLUTION,
                        List.of(paradox1, paradox2),
                        null,
                        null,
                        null,
                        Instant.EPOCH.plusSeconds(60),
                        0,
                        null));
    }

    @Test
    void applyParadoxResolved_oneOfTwoPending_keepsPhaseOpen() {
        var paradox1 = UUID.randomUUID();
        var paradox2 = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(
                        new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(paradox1, paradox2))));

        applier.applyParadoxResolved(new ParadoxResolvedPayload(gameId, 1, paradox1, List.of(UUID.randomUUID())));

        then(gameProjections).should().save(new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(paradox2)));
    }

    @Test
    void applyParadoxCascaded_rejectsMissingFindings() {
        var payload =
                new ParadoxCascadedPayload(gameId, 1, UUID.randomUUID(), null, UUID.randomUUID(), List.of(), null);
        assertThatThrownBy(() -> applier.applyParadoxCascaded(payload))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("paradoxIds");
    }

    @Test
    void applyParadoxCascaded_rejectsEmptyFindings() {
        var payload =
                new ParadoxCascadedPayload(gameId, 1, UUID.randomUUID(), List.of(), UUID.randomUUID(), List.of(), null);
        assertThatThrownBy(() -> applier.applyParadoxCascaded(payload))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("paradoxIds");
    }

    @Test
    void applyParadoxCascaded_lastPending_closesPhaseBackToResolution() {
        var paradoxId = UUID.randomUUID();
        var cascaded = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(paradoxId))));

        applier.applyParadoxCascaded(
                new ParadoxCascadedPayload(gameId, 1, paradoxId, List.of(paradoxId), cascaded, List.of(), null));

        then(gameProjections)
                .should()
                .save(new GameProjection(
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
                        List.of(cascaded),
                        null));
    }

    @Test
    void applyParadoxCascaded_multipleFindingsOnOneEvent_closesAllAtOnce() {
        var firstId = UUID.randomUUID();
        var secondId = UUID.randomUUID();
        var cascaded = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(
                        new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(firstId, secondId))));

        applier.applyParadoxCascaded(
                new ParadoxCascadedPayload(gameId, 1, firstId, List.of(firstId, secondId), cascaded, List.of(), null));

        then(gameProjections)
                .should()
                .save(new GameProjection(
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
                        List.of(cascaded),
                        null));
    }

    @Test
    void applyParadoxCascaded_otherEventAndNewFinding_keepsOnlyOtherEventPending() {
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        var newlyDetectedId = UUID.randomUUID();
        var cascaded = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(
                        new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(firstEventId, secondEventId))));

        applier.applyParadoxCascaded(new ParadoxCascadedPayload(
                gameId, 1, firstEventId, List.of(firstEventId, newlyDetectedId), cascaded, List.of(), null));

        then(gameProjections)
                .should()
                .save(new GameProjection(
                        gameId,
                        1,
                        Phase.PARADOX_RESOLUTION,
                        List.of(secondEventId),
                        null,
                        null,
                        null,
                        null,
                        0,
                        null,
                        List.of(),
                        List.of(cascaded),
                        null));
    }

    @Test
    void applyParadoxCascaded_appendsToExistingCascadedEventsInFirstCascadeOrder() {
        var paradoxId = UUID.randomUUID();
        var firstCascaded = UUID.randomUUID();
        var secondCascaded = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(
                        gameId,
                        1,
                        Phase.PARADOX_RESOLUTION,
                        List.of(paradoxId),
                        null,
                        null,
                        null,
                        null,
                        0,
                        null,
                        List.of(),
                        List.of(firstCascaded),
                        null)));

        applier.applyParadoxCascaded(
                new ParadoxCascadedPayload(gameId, 1, paradoxId, List.of(paradoxId), secondCascaded, List.of(), null));

        then(gameProjections)
                .should()
                .save(new GameProjection(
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
                        List.of(firstCascaded, secondCascaded),
                        null));
    }

    @Test
    void applyParadoxCascaded_redeliveredForTheSameEvent_leavesTheRecordedOrderUnchanged() {
        var paradoxId = UUID.randomUUID();
        var cascaded = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(
                        gameId,
                        1,
                        Phase.PARADOX_RESOLUTION,
                        List.of(paradoxId),
                        null,
                        null,
                        null,
                        null,
                        0,
                        null,
                        List.of(),
                        List.of(cascaded),
                        null)));

        applier.applyParadoxCascaded(
                new ParadoxCascadedPayload(gameId, 1, paradoxId, List.of(paradoxId), cascaded, List.of(), null));

        then(gameProjections)
                .should()
                .save(new GameProjection(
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
                        List.of(cascaded),
                        null));
    }

    @Test
    void applyParadoxResolved_doesNotRecordACascade() {
        var paradoxId = UUID.randomUUID();
        var cascaded = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(
                        gameId,
                        1,
                        Phase.PARADOX_RESOLUTION,
                        List.of(paradoxId),
                        null,
                        null,
                        null,
                        null,
                        0,
                        null,
                        List.of(),
                        List.of(cascaded),
                        null)));

        applier.applyParadoxResolved(new ParadoxResolvedPayload(gameId, 1, paradoxId, List.of(UUID.randomUUID())));

        then(gameProjections)
                .should()
                .save(new GameProjection(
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
                        List.of(cascaded),
                        null));
    }

    @Test
    void applyParadoxCascaded_replayedAfterClosure_doesNotReopenPhase() {
        var paradoxId = UUID.randomUUID();
        var event = UUID.randomUUID();
        var closed = new GameProjection(gameId, 1, Phase.RESOLUTION);
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(closed), Optional.of(closed.withCascade(event)));
        var payload = new ParadoxCascadedPayload(gameId, 1, paradoxId, List.of(paradoxId), event, List.of(), null);
        applier.applyParadoxCascaded(payload);
        applier.applyParadoxCascaded(payload);
        then(gameProjections).should().save(closed.withCascade(event));
    }

    @Test
    void applyParadoxResolved_mixedWithCascade_closesOnceBothTerminal() {
        var paradox1 = UUID.randomUUID();
        var paradox2 = UUID.randomUUID();
        var cascaded = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(
                        new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(paradox1, paradox2))));

        applier.applyParadoxResolved(new ParadoxResolvedPayload(gameId, 1, paradox1, List.of(UUID.randomUUID())));

        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(paradox2))));

        applier.applyParadoxCascaded(
                new ParadoxCascadedPayload(gameId, 1, paradox2, List.of(paradox2), cascaded, List.of(), null));

        then(gameProjections)
                .should()
                .save(new GameProjection(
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
                        List.of(cascaded),
                        null));
    }

    @Test
    void applyParadoxResolved_notPending_isNoOp() {
        var paradoxId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION, List.of())));

        applier.applyParadoxResolved(new ParadoxResolvedPayload(gameId, 1, paradoxId, List.of(UUID.randomUUID())));

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyParadoxResolutionPhaseStarted_beforeGameStarted_appliesAgainstEnsuredAnchor() {
        var paradoxId = UUID.randomUUID();

        applier.applyParadoxResolutionPhaseStarted(
                new ParadoxResolutionPhaseStartedPayload(gameId, 1, List.of(paradoxId), List.of(), 60), Instant.EPOCH);

        then(gameProjections)
                .should()
                .save(new GameProjection(
                        gameId,
                        1,
                        Phase.PARADOX_RESOLUTION,
                        List.of(paradoxId),
                        null,
                        null,
                        null,
                        Instant.EPOCH.plusSeconds(60),
                        0,
                        null));
    }

    @Test
    void applyParadoxResolved_beforeGameStarted_closesAgainstEnsuredAnchorWithoutRetry() {
        var paradoxId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(paradoxId))));

        applier.applyParadoxResolved(new ParadoxResolvedPayload(gameId, 1, paradoxId, List.of(UUID.randomUUID())));

        then(gameProjections).should().save(new GameProjection(gameId, 1, Phase.RESOLUTION, List.of()));
    }

    @Test
    void applyEventsDrawn_forFutureEra_advancesProjectionBeforeExposingActiveEvents() {
        var eventId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ERA_END)));

        applier.applyEventsDrawn(new EventsDrawnPayload(
                gameId,
                2,
                List.of(new EventsDrawnFutureEvent(
                        eventId,
                        null,
                        null,
                        null,
                        "Next-era event",
                        List.of(),
                        io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CarryOverState.FRESH))));

        then(gameProjections).should().save(new GameProjection(gameId, 2, Phase.ERA_START));
        then(gameActiveEvents).should().save(eq(gameId), any());
    }

    @Test
    void applyParadoxResolutionPhaseStarted_forAFutureEra_savesThatFutureEraNumber() {
        var paradoxId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applyParadoxResolutionPhaseStarted(
                new ParadoxResolutionPhaseStartedPayload(gameId, 2, List.of(paradoxId), List.of(), 60), Instant.EPOCH);

        then(gameProjections)
                .should()
                .save(new GameProjection(
                        gameId,
                        2,
                        Phase.PARADOX_RESOLUTION,
                        List.of(paradoxId),
                        null,
                        null,
                        null,
                        Instant.EPOCH.plusSeconds(60),
                        0,
                        null));
    }

    @Test
    void applyParadoxResolutionPhaseStarted_arrivingAfterEraEnd_doesNotReopenTerminalPhase() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ERA_END)));

        applier.applyParadoxResolutionPhaseStarted(
                new ParadoxResolutionPhaseStartedPayload(gameId, 1, List.of(UUID.randomUUID()), List.of(), 60),
                Instant.EPOCH);

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyParadoxResolutionPhaseStarted_forPastEra_isSkipped() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyParadoxResolutionPhaseStarted(
                new ParadoxResolutionPhaseStartedPayload(gameId, 1, List.of(UUID.randomUUID()), List.of(), 60),
                Instant.EPOCH);

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyParadoxResolved_delayedPastGameEnded_doesNotReopenTerminalPhase() {
        var paradoxId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.GAME_ENDED, List.of(paradoxId))));

        applier.applyParadoxResolved(new ParadoxResolvedPayload(gameId, 1, paradoxId, List.of(UUID.randomUUID())));

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyParadoxCascaded_delayedPastEraEnd_doesNotReopenTerminalPhase() {
        var paradoxId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ERA_END, List.of(paradoxId))));

        applier.applyParadoxCascaded(new ParadoxCascadedPayload(
                gameId, 1, paradoxId, List.of(paradoxId), UUID.randomUUID(), List.of(), null));

        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyAdjustedBandsPublished_storesBandsWithRoundTwoAge() {
        var eventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_3)));

        applier.applyAdjustedBandsPublished(new AdjustedBandsPublishedPayload(
                gameId,
                1,
                List.of(new AdjustedBandsPublishedEventBandState(
                        eventId,
                        List.of(new AdjustedBandsPublishedOutcomeBandState(
                                outcomeId,
                                io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ProbabilityBand
                                        .HIGH))))));

        var captor = ArgumentCaptor.forClass(List.class);
        then(publicBands).should().replaceAll(eq(gameId), eq(1), captor.capture());
        var bands = (List<PublicBand>) captor.getValue();
        assertThat(bands).hasSize(1);
        assertThat(bands.getFirst().eventId()).isEqualTo(eventId);
        assertThat(bands.getFirst().observedInRound()).isEqualTo(2);
        assertThat(bands.getFirst().outcomes()).containsExactly(new PublicBand.OutcomeBand(outcomeId, "HIGH"));
    }

    @Test
    void applyAdjustedBandsPublished_replacesBandsForSameGameAndEra() {
        var eventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_3)));

        applier.applyAdjustedBandsPublished(new AdjustedBandsPublishedPayload(
                gameId,
                1,
                List.of(new AdjustedBandsPublishedEventBandState(
                        eventId,
                        List.of(new AdjustedBandsPublishedOutcomeBandState(
                                outcomeId,
                                io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.ProbabilityBand
                                        .LOW))))));

        var captor = ArgumentCaptor.forClass(List.class);
        then(publicBands).should().replaceAll(eq(gameId), eq(1), captor.capture());
        var bands = (List<PublicBand>) captor.getValue();
        assertThat(bands).hasSize(1);
        assertThat(bands.getFirst().outcomes()).containsExactly(new PublicBand.OutcomeBand(outcomeId, "LOW"));
    }

    @Test
    void applyAdjustedBandsPublished_forStaleEra_isSkipped() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyAdjustedBandsPublished(new AdjustedBandsPublishedPayload(gameId, 1, List.of()));

        then(publicBands).should(never()).replaceAll(any(), anyInt(), any());
    }

    @Test
    void applyActivistDeclarationRecorded_storesPublicFactAndOwnSubmission() {
        var playerId = UUID.randomUUID();
        var targetEventId = UUID.randomUUID();
        var targetOutcomeId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applyActivistDeclarationRecorded(new ActivistDeclarationRecordedPayload(
                gameId, 1, 1, playerId, ActivistDeclarationMode.RALLY, targetEventId, targetOutcomeId, null, null));

        then(publicDeclarations)
                .should()
                .upsert(new PublicDeclaration(gameId, 1, playerId, "RALLY", targetEventId, targetOutcomeId));
        then(playerSubmissions)
                .should()
                .upsert(new PlayerSubmission(
                        gameId,
                        playerId,
                        1,
                        null,
                        PlayerSubmission.SubmissionWindow.DECLARATION,
                        null,
                        null,
                        null,
                        null));
    }

    @Test
    void applyExposeSignatureRevealed_storesRoundTwoFactWithSignature() {
        var activist = UUID.randomUUID();
        var target = UUID.randomUUID();
        var targetEventId = UUID.randomUUID();
        var sourceOutcomeId = UUID.randomUUID();
        var targetOutcomeId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_2)));

        applier.applyExposeSignatureRevealed(new ExposeSignatureRevealedPayload(
                gameId,
                1,
                2,
                activist,
                target,
                new ExposeInfluenceSignature(
                        InfluenceSignatureType.SWING, targetEventId, sourceOutcomeId, targetOutcomeId)));

        then(exposeFacts)
                .should()
                .upsert(new ExposeFact(
                        gameId,
                        1,
                        activist,
                        target,
                        2,
                        "SWING",
                        targetEventId,
                        sourceOutcomeId,
                        targetOutcomeId,
                        false));
    }

    @Test
    void applyExposeBehaviorChanged_storesRoundThreeFactWithoutSignature() {
        var activist = UUID.randomUUID();
        var target = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_3)));

        applier.applyExposeBehaviorChanged(new ExposeBehaviorChangedPayload(gameId, 1, 3, activist, target));

        then(exposeFacts).should().upsert(new ExposeFact(gameId, 1, activist, target, 3, null, null, null, null, true));
    }

    @Test
    void applySpecialActionPlayed_recordsOwnSpecialSubmission() {
        var playerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applySpecialActionPlayed(new SpecialActionPlayedPayload(
                gameId,
                1,
                1,
                playerId,
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.Faction.ERASERS,
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.SpecialAction.ANNIHILATE,
                null,
                null,
                null,
                null,
                null));

        then(playerSubmissions)
                .should()
                .upsert(new PlayerSubmission(
                        gameId,
                        playerId,
                        1,
                        1,
                        PlayerSubmission.SubmissionWindow.ACTION,
                        PlayerSubmission.SubmissionChoice.SPECIAL,
                        null,
                        "ANNIHILATE",
                        null));
    }

    @Test
    void applySpecialActionPlayed_recordsRewriteTargets() {
        var playerId = UUID.randomUUID();
        var targetEventId = UUID.randomUUID();
        var targetOutcomeId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_2)));

        applier.applySpecialActionPlayed(new SpecialActionPlayedPayload(
                gameId,
                1,
                2,
                playerId,
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.Faction.REVISIONISTS,
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.SpecialAction.REWRITE,
                null,
                null,
                targetEventId,
                targetOutcomeId,
                null));

        then(playerSubmissions)
                .should()
                .upsert(new PlayerSubmission(
                        gameId,
                        playerId,
                        1,
                        2,
                        PlayerSubmission.SubmissionWindow.ACTION,
                        PlayerSubmission.SubmissionChoice.SPECIAL,
                        null,
                        "REWRITE",
                        new PlayerSubmission.Targets(targetEventId, null, targetOutcomeId, null, null, null, null)));
    }

    @Test
    void applyBothPassKinds_recordsDistinctWindowsWithoutDetail() {
        var playerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applyActionRoundPassed(
                new io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.ActionRoundPassedPayload(
                        gameId, 1, 1, playerId));
        applier.applyParadoxResolutionPassed(
                new io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract
                        .ParadoxResolutionPassedPayload(gameId, 1, playerId));

        then(playerSubmissions)
                .should()
                .upsert(new PlayerSubmission(
                        gameId,
                        playerId,
                        1,
                        1,
                        PlayerSubmission.SubmissionWindow.ACTION,
                        PlayerSubmission.SubmissionChoice.PASS,
                        null,
                        null,
                        null));
        then(playerSubmissions)
                .should()
                .upsert(new PlayerSubmission(
                        gameId,
                        playerId,
                        1,
                        null,
                        PlayerSubmission.SubmissionWindow.PARADOX_RESOLUTION,
                        PlayerSubmission.SubmissionChoice.PASS,
                        null,
                        null,
                        null));
    }

    @Test
    void applyEligibleCards_storesOnlyNamedPlayersOfferAndRejectsStaleEra() {
        var playerId = UUID.randomUUID();
        var cardId = UUID.randomUUID();
        var payload = new io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract
                .ParadoxResolutionCardsOfferedPayload(
                gameId,
                1,
                playerId,
                List.of(
                        new io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract
                                .EligibleResolutionCard(
                                cardId,
                                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardType
                                        .STABILIZE,
                                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardGrade.I)));
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(
                        Optional.of(new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION)),
                        Optional.of(new GameProjection(gameId, 2, Phase.ERA_START)));

        applier.applyParadoxResolutionCardsOffered(payload);
        applier.applyParadoxResolutionCardsOffered(payload);

        then(resolutionCardOffers)
                .should()
                .upsert(new ResolutionCardOffer(
                        gameId, playerId, 1, List.of(new ResolutionCardOffer.Card(cardId, "STABILIZE", "I"))));
    }

    @Test
    void applyParadoxResolutionCardPlayed_recordsOwnParadoxSubmission() {
        var playerId = UUID.randomUUID();
        var cardInstanceId = UUID.randomUUID();
        var targetEventId = UUID.randomUUID();
        var targetOutcomeId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(
                        new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(UUID.randomUUID()))));

        applier.applyParadoxResolutionCardPlayed(new ParadoxResolutionCardPlayedPayload(
                gameId,
                1,
                playerId,
                cardInstanceId,
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardType.STABILIZE,
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardGrade.I,
                targetEventId,
                targetOutcomeId));

        then(playerSubmissions)
                .should()
                .upsert(new PlayerSubmission(
                        gameId,
                        playerId,
                        1,
                        null,
                        PlayerSubmission.SubmissionWindow.PARADOX_RESOLUTION,
                        PlayerSubmission.SubmissionChoice.CARD,
                        new PlayerSubmission.SubmittedCard(cardInstanceId, "STABILIZE", "I", null),
                        null,
                        new PlayerSubmission.Targets(targetEventId, null, targetOutcomeId, null, null, null, null)));
    }

    @Test
    void applyHandSelected_recordsOwnHandSelectionSubmission() {
        var playerId = UUID.randomUUID();
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of())));
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ERA_START)));

        applier.applyHandSelected(new HandSelectedPayload(
                gameId,
                1,
                playerId,
                HandSelectionOrigin.PLAYER,
                List.of(
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.PUSH,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                1),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.SCAN,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                2),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.TRACE,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                3),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.JAM,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                4),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.STALL,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                5))));

        then(playerSubmissions)
                .should()
                .upsert(new PlayerSubmission(
                        gameId,
                        playerId,
                        1,
                        null,
                        PlayerSubmission.SubmissionWindow.HAND_SELECTION,
                        null,
                        null,
                        null,
                        null));
    }

    @Test
    void applyHandSelected_timeoutRandom_replacesHandButSkipsSubmission() {
        var playerId = UUID.randomUUID();
        var selectedCardId = UUID.randomUUID();
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of())));
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ERA_START)));

        applier.applyHandSelected(new HandSelectedPayload(
                gameId,
                1,
                playerId,
                HandSelectionOrigin.TIMEOUT_RANDOM,
                List.of(
                        new HandDealtCardInstance(
                                selectedCardId,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.PUSH,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                1),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.SCAN,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                2),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.TRACE,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                3),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.JAM,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                4),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.STALL,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                5))));

        then(playerGameStates).should().save(any(PlayerGameState.class));
        then(playerSubmissions).should(never()).upsert(any());
    }

    @Test
    void applyHandSelected_forStaleEra_isSkippedEntirely() {
        var playerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyHandSelected(new HandSelectedPayload(
                gameId,
                1,
                playerId,
                HandSelectionOrigin.PLAYER,
                List.of(
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.PUSH,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                1),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.SCAN,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                2),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.TRACE,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                3),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.JAM,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                4),
                        new HandDealtCardInstance(
                                UUID.randomUUID(),
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardType.STALL,
                                io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.CardGrade.I,
                                5))));

        then(playerGameStates).shouldHaveNoInteractions();
        then(playerSubmissions).should(never()).upsert(any());
        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyEraEnded_clearsRecoverableEraState() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION)));

        applier.applyEraEnded(new EraEndedPayload(gameId, 1, 0, 2));

        then(publicBands).should().deleteByGameIdAndEraNumber(gameId, 1);
        then(publicDeclarations).should().deleteByGameIdAndEraNumber(gameId, 1);
        then(exposeFacts).should().deleteByGameIdAndEraNumber(gameId, 1);
        then(playerSubmissions).should().deleteByGameIdAndEraNumber(gameId, 1);
        then(detectedParadoxes).should().deleteByGameIdAndEraNumber(gameId, 1);
    }

    @Test
    void applyGameEnded_recordsTerminalReasonAndScores() {
        var playerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION)));

        applier.applyGameEnded(new GameEndedPayload(
                gameId,
                "WIN_CONDITION_MET",
                List.of(new GameEndedPlayerScoreResult(playerId, Faction.WEAVERS, 20, null, null))));

        then(terminalResults)
                .should()
                .saveEndReasonAndScores(
                        eq(gameId),
                        eq("WIN_CONDITION_MET"),
                        eq(List.of(new TerminalResult.TerminalScore(playerId, "WEAVERS", 20))));
        then(publicBands).should().deleteByGameId(gameId);
        then(playerSubmissions).should().deleteByGameId(gameId);
        then(detectedParadoxes).should().deleteByGameId(gameId);
    }

    @Test
    void applyGameEnded_allPlayersAbandoned_recordsEveryScoreWithoutAddingWinners() {
        var firstPlayer = UUID.randomUUID();
        var secondPlayer = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION)));

        applier.applyGameEnded(new GameEndedPayload(
                gameId,
                "ALL_PLAYERS_ABANDONED",
                List.of(
                        new GameEndedPlayerScoreResult(firstPlayer, Faction.PROPHETS, 12, null, null),
                        new GameEndedPlayerScoreResult(secondPlayer, Faction.WEAVERS, 7, null, null))));

        then(terminalResults)
                .should()
                .saveEndReasonAndScores(
                        eq(gameId),
                        eq("ALL_PLAYERS_ABANDONED"),
                        eq(List.of(
                                new TerminalResult.TerminalScore(firstPlayer, "PROPHETS", 12),
                                new TerminalResult.TerminalScore(secondPlayer, "WEAVERS", 7))));
        then(terminalResults).should(never()).addWinners(any(), any());
    }

    @Test
    void applyWinConditionMet_addsWinnerAndAdvancesRevision() {
        var winnerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applyWinConditionMet(
                new WinConditionMetPayload(gameId, winnerId, Faction.PROPHETS, 20, "SCORE_THRESHOLD", null));

        then(terminalResults)
                .should()
                .addWinners(
                        eq(gameId),
                        eq(List.of(new TerminalResult.TerminalWinner(
                                winnerId, "PROPHETS", "SCORE_THRESHOLD", List.of("SCORE_THRESHOLD")))));
        then(gameProjections).should().save(any(GameProjection.class));
    }

    @Test
    void applyWinConditionMet_doubleCondition_preservesPublishedOrder() {
        var winnerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applyWinConditionMet(new WinConditionMetPayload(
                gameId,
                winnerId,
                Faction.PROPHETS,
                24,
                "SCORE_THRESHOLD",
                List.of(WinCondition.SCORE_THRESHOLD, WinCondition.FACTION_OBJECTIVE)));

        then(terminalResults)
                .should()
                .addWinners(
                        eq(gameId),
                        eq(List.of(new TerminalResult.TerminalWinner(
                                winnerId,
                                "PROPHETS",
                                "SCORE_THRESHOLD",
                                List.of("SCORE_THRESHOLD", "FACTION_OBJECTIVE")))));
    }

    @Test
    void applyWinConditionMet_objectiveOnlyWithoutList_fallsBackToWinType() {
        var winnerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applyWinConditionMet(
                new WinConditionMetPayload(gameId, winnerId, Faction.ACTIVISTS, 18, "FACTION_OBJECTIVE", null));

        then(terminalResults)
                .should()
                .addWinners(
                        eq(gameId),
                        eq(List.of(new TerminalResult.TerminalWinner(
                                winnerId, "ACTIVISTS", "FACTION_OBJECTIVE", List.of("FACTION_OBJECTIVE")))));
    }

    @Test
    void applyWinConditionMet_lastPlayerStanding_carriesNoList() {
        var winnerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applyWinConditionMet(
                new WinConditionMetPayload(gameId, winnerId, Faction.WEAVERS, 9, "LAST_PLAYER_STANDING", null));

        then(terminalResults)
                .should()
                .addWinners(
                        eq(gameId),
                        eq(List.of(
                                new TerminalResult.TerminalWinner(winnerId, "WEAVERS", "LAST_PLAYER_STANDING", null))));
    }

    @Test
    void applyWinConditionMet_redelivery_keepsSingleOrderedList() {
        var winnerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        var payload = new WinConditionMetPayload(
                gameId,
                winnerId,
                Faction.PROPHETS,
                24,
                "SCORE_THRESHOLD",
                List.of(WinCondition.SCORE_THRESHOLD, WinCondition.FACTION_OBJECTIVE));

        applier.applyWinConditionMet(payload);
        applier.applyWinConditionMet(payload);

        then(terminalResults)
                .should(times(2))
                .addWinners(
                        eq(gameId),
                        eq(List.of(new TerminalResult.TerminalWinner(
                                winnerId,
                                "PROPHETS",
                                "SCORE_THRESHOLD",
                                List.of("SCORE_THRESHOLD", "FACTION_OBJECTIVE")))));
    }

    @Test
    void applyAdjustedBandsPublished_republication_replacesBands() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_3)));

        applier.applyAdjustedBandsPublished(new AdjustedBandsPublishedPayload(gameId, 1, List.of()));

        then(publicBands).should().replaceAll(gameId, 1, List.of());
    }

    @Test
    void applyCardPlayed_forStaleEra_preservesCurrentHandAndSkipsSubmission() {
        var playerId = UUID.randomUUID();
        var playedCard = new HandCard(UUID.randomUUID(), "PUSH");
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyCardPlayed(new CardPlayedPayload(
                gameId,
                1,
                1,
                playerId,
                playedCard.cardInstanceId(),
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardType.PUSH,
                io.github.temporalrift.asyncapi.actionevents.GeneratedChannelContract.CardGrade.I,
                null,
                null,
                null,
                null,
                null,
                null,
                null));

        then(playerSubmissions).should(never()).upsert(any());
        then(playerGameStates).shouldHaveNoInteractions();
    }

    @Test
    void applyTimelineStabilized_addsWinnersAndAdvancesRevision() {
        var winnerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));

        applier.applyTimelineStabilized(new TimelineStabilizedPayload(
                gameId, List.of(new TimelineStabilizedPlayerFactionResult(winnerId, Faction.PROPHETS, 2)), List.of()));

        then(terminalResults)
                .should()
                .addWinners(eq(gameId), eq(List.of(new TerminalResult.TerminalWinner(winnerId, "PROPHETS"))));
        then(gameProjections).should().save(any(GameProjection.class));
    }

    @Test
    void applyTimelineCollapsed_forStaleEra_isSkipped() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyTimelineCollapsed(new TimelineCollapsedPayload(gameId, 1, List.of(), List.of()));

        then(terminalResults).should(never()).addWinners(any(), any());
    }

    @Test
    void applyInfluenceTraced_storesMimicInfluencersForTheTracingViewer() {
        var viewerId = UUID.randomUUID();
        var targetEventId = UUID.randomUUID();
        var cardInfluencer = UUID.randomUUID();
        var mimicInfluencer = UUID.randomUUID();

        applier.applyInfluenceTraced(new InfluenceTracedPayload(
                gameId,
                1,
                2,
                viewerId,
                targetEventId,
                List.of(cardInfluencer, mimicInfluencer),
                List.of(mimicInfluencer)));

        then(revealedInfluenceIntel)
                .should()
                .upsertLatest(new RevealedInfluenceIntel(
                        gameId,
                        viewerId,
                        1,
                        targetEventId,
                        2,
                        List.of(cardInfluencer, mimicInfluencer),
                        List.of(mimicInfluencer)));
    }

    @Test
    void applyInfluenceTraced_missingListsAreStoredAsEmpty() {
        var viewerId = UUID.randomUUID();
        var targetEventId = UUID.randomUUID();

        applier.applyInfluenceTraced(new InfluenceTracedPayload(gameId, 1, 2, viewerId, targetEventId, null, null));

        then(revealedInfluenceIntel)
                .should()
                .upsertLatest(new RevealedInfluenceIntel(gameId, viewerId, 1, targetEventId, 2, List.of(), List.of()));
    }

    @Test
    void applyDeclarationWindowOpened_recordsTheCurrentEraDeadline() {
        var expiresAt = Instant.parse("2030-01-01T10:00:30Z");
        var projection = new GameProjection(gameId, 2, Phase.ERA_START);
        given(gameProjections.findByGameIdForUpdate(gameId)).willReturn(Optional.of(projection));

        applier.applyDeclarationWindowOpened(new DeclarationWindowOpenedPayload(gameId, 2, expiresAt));

        then(declarationWindows).should().saveIfAbsent(new DeclarationWindow(gameId, 2, expiresAt));
        then(gameProjections).should().save(projection);
    }

    @Test
    void applyDeclarationWindowOpened_beforeItsEraStarts_isRetainedForThatEra() {
        var expiresAt = Instant.parse("2030-01-01T10:00:30Z");
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_3)));

        applier.applyDeclarationWindowOpened(new DeclarationWindowOpenedPayload(gameId, 2, expiresAt));

        then(declarationWindows).should().saveIfAbsent(new DeclarationWindow(gameId, 2, expiresAt));
    }

    @Test
    void applyDeclarationWindowOpened_priorOrClosedEraDoesNotChangeState() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyDeclarationWindowOpened(
                new DeclarationWindowOpenedPayload(gameId, 2, Instant.parse("2030-01-01T10:00:45Z")));
        applier.applyDeclarationWindowOpened(
                new DeclarationWindowOpenedPayload(gameId, 1, Instant.parse("2030-01-01T10:00:15Z")));

        then(declarationWindows).should(never()).saveIfAbsent(any());
        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyActionRoundStarted_firstRound_closesTheDeclarationWindow() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ERA_START)));

        applier.applyActionRoundStarted(new ActionRoundStartedPayload(gameId, 2, 1, 45, List.of()), Instant.EPOCH);

        then(declarationWindows).should().deleteByGameIdAndEraNumber(gameId, 2);
        then(declarationOffers).should().deleteByGameIdAndEraNumber(gameId, 2);
    }

    @Test
    void applyDeclarationOptionsOffered_beforeTheWindowOpens_keepsTheFirstRecipientScopedOffer() {
        var playerId = UUID.randomUUID();
        var projection = new GameProjection(gameId, 2, Phase.ERA_START);
        given(gameProjections.findByGameIdForUpdate(gameId)).willReturn(Optional.of(projection));
        given(declarationOffers.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(Optional.empty());

        applier.applyDeclarationOptionsOffered(
                new DeclarationOptionsOfferedPayload(gameId, 2, playerId, List.of(ActivistDeclarationMode.RALLY)));

        then(declarationOffers)
                .should()
                .saveIfAbsent(new DeclarationOffer(gameId, playerId, 2, List.of(DeclarationOffer.Mode.RALLY)));
        then(gameProjections).should().save(projection);
    }

    @Test
    void applyDeclarationOptionsOffered_redelivery_keepsTheRecordedOffer() {
        var playerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ERA_START)));
        given(declarationOffers.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(
                        Optional.of(new DeclarationOffer(gameId, playerId, 2, List.of(DeclarationOffer.Mode.RALLY))));

        applier.applyDeclarationOptionsOffered(
                new DeclarationOptionsOfferedPayload(gameId, 2, playerId, List.of(ActivistDeclarationMode.MOMENTUM)));

        then(declarationOffers).should(never()).saveIfAbsent(any());
        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyDeclarationOptionsOffered_afterTheFirstActionRound_isDiscarded() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));

        applier.applyDeclarationOptionsOffered(new DeclarationOptionsOfferedPayload(
                gameId, 2, UUID.randomUUID(), List.of(ActivistDeclarationMode.RALLY)));

        then(declarationOffers).should(never()).saveIfAbsent(any());
    }

    private static io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.EraStanding standing(
            UUID playerId, int eraScore, int awardNumerator, int awardDenominator, int numerator, int denominator) {
        return new io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.EraStanding(
                playerId,
                eraScore,
                true,
                new io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.MatchPoints(
                        awardNumerator, awardDenominator),
                new io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.MatchPoints(
                        numerator, denominator));
    }

    @Test
    void applyGameStarted_storesTheVictoryRulesUnchanged() {
        applier.applyGameStarted(new GameStartedPayload(
                gameId,
                UUID.randomUUID(),
                List.of(),
                3,
                30,
                new io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.VictoryRules(
                        io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.StandingsFormat
                                .ERA_PLACEMENT,
                        List.of(2, 1),
                        false,
                        null),
                null));

        then(victoryRules)
                .should()
                .saveIfAbsent(new VictoryRules(
                        gameId, VictoryRules.StandingsFormat.ERA_PLACEMENT, List.of(2, 1), false, null));
    }

    @Test
    void applyGameStarted_withoutVictoryRules_storesNone() {
        applier.applyGameStarted(new GameStartedPayload(gameId, UUID.randomUUID(), List.of(), 3, 30, null, null));

        then(victoryRules).shouldHaveNoInteractions();
    }

    @Test
    void applyGameStarted_withAnUnknownStandingsFormat_storesNone() {
        applier.applyGameStarted(new GameStartedPayload(
                gameId,
                UUID.randomUUID(),
                List.of(),
                3,
                30,
                new io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.VictoryRules(
                        io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.StandingsFormat.UNKNOWN,
                        null,
                        false,
                        null),
                null));

        then(victoryRules).shouldHaveNoInteractions();
    }

    @Test
    void applyEraStandingsUpdated_setsEachSeatsCumulativeMatchPoints() {
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var third = UUID.randomUUID();
        for (var playerId : List.of(first, second, third)) {
            given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId))
                    .willReturn(Optional.of(new GamePlayer(playerId, 0, true, null)));
        }

        applier.applyEraStandingsUpdated(new EraStandingsUpdatedPayload(
                gameId,
                1,
                List.of(
                        standing(first, 9, 2, 1, 2, 1),
                        standing(second, 5, 1, 2, 1, 2),
                        standing(third, 5, 1, 2, 1, 2))));

        then(gamePlayers)
                .should()
                .save(gameId, new GamePlayer(first, 0, true, null).withMatchPoints(1, new MatchPoints(2, 1)));
        then(gamePlayers)
                .should()
                .save(gameId, new GamePlayer(second, 0, true, null).withMatchPoints(1, new MatchPoints(1, 2)));
        then(gamePlayers)
                .should()
                .save(gameId, new GamePlayer(third, 0, true, null).withMatchPoints(1, new MatchPoints(1, 2)));
    }

    @Test
    void applyEraStandingsUpdated_forAnOlderEra_keepsTheLaterMatchPoints() {
        var playerId = UUID.randomUUID();
        var stored = new GamePlayer(playerId, 0, true, null).withMatchPoints(2, new MatchPoints(5, 2));
        given(gamePlayers.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.of(stored));

        applier.applyEraStandingsUpdated(
                new EraStandingsUpdatedPayload(gameId, 1, List.of(standing(playerId, 4, 1, 1, 1, 1))));

        then(gamePlayers).should(never()).save(any(), any());
        then(gameProjections).should(never()).save(any());
    }

    @Test
    void malformedStandingsRejectTheWholeFactBeforeWritingAnySeat() {
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var payload = new EraStandingsUpdatedPayload(
                gameId, 1, List.of(standing(first, 9, 2, 1, 2, 1), standing(second, 5, 1, 2, 1, 0)));

        assertThatThrownBy(() -> applier.applyEraStandingsUpdated(payload))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("denominator");
        then(gamePlayers).shouldHaveNoInteractions();
        then(gameProjections).should(never()).save(any());
    }

    @Test
    void endedGameIgnoresLateScoreAndStandingsUpdates() {
        var playerId = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.GAME_ENDED)));

        applier.applyScoresUpdated(
                new ScoresUpdatedPayload(gameId, 1, List.of(new ScoreUpdate(playerId, null, 2, "REASON", null, 6))));
        applier.applyEraStandingsUpdated(
                new EraStandingsUpdatedPayload(gameId, 1, List.of(standing(playerId, 4, 1, 1, 1, 1))));

        then(gamePlayers).shouldHaveNoInteractions();
        then(gameProjections).should(never()).save(any());
    }

    @Test
    void applyGameEnded_copiesFinalMatchPointsWhenPresent() {
        var placed = UUID.randomUUID();
        var total = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 3, Phase.RESOLUTION)));

        applier.applyGameEnded(new GameEndedPayload(
                gameId,
                "ERA_LIMIT_REACHED",
                List.of(
                        new GameEndedPlayerScoreResult(
                                placed,
                                Faction.WEAVERS,
                                14,
                                null,
                                new io.github.temporalrift.asyncapi.sessionevents.GeneratedChannelContract.MatchPoints(
                                        5, 2)),
                        new GameEndedPlayerScoreResult(total, Faction.ERASERS, 9, null, null))));

        then(terminalResults)
                .should()
                .saveEndReasonAndScores(
                        gameId,
                        "ERA_LIMIT_REACHED",
                        List.of(
                                new TerminalResult.TerminalScore(placed, "WEAVERS", 14, new MatchPoints(5, 2)),
                                new TerminalResult.TerminalScore(total, "ERASERS", 9, null)));
        then(blockedAnnihilations).should().deleteByGameId(gameId);
    }

    @Test
    void applyAnnihilationResolved_whenBlocked_recordsTheCallerOnlyFact() {
        var eraser = UUID.randomUUID();
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_2)));

        applier.applyAnnihilationResolved(new AnnihilationResolvedPayload(
                gameId, 2, 2, eraser, UUID.randomUUID(), UUID.randomUUID(), false, null, true, true));

        then(blockedAnnihilations).should().saveIfAbsent(new BlockedAnnihilation(gameId, eraser, 2, 2));
    }

    @Test
    void applyAnnihilationResolved_notBlocked_recordsNothing() {
        applier.applyAnnihilationResolved(new AnnihilationResolvedPayload(
                gameId, 2, 2, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), true, null, true, null));
        applier.applyAnnihilationResolved(new AnnihilationResolvedPayload(
                gameId, 2, 2, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), true, null, true, false));

        then(blockedAnnihilations).shouldHaveNoInteractions();
    }

    @Test
    void applyAnnihilationResolved_forAPastEra_recordsNothing() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 3, Phase.ERA_START)));

        applier.applyAnnihilationResolved(new AnnihilationResolvedPayload(
                gameId, 2, 2, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), false, null, true, true));

        then(blockedAnnihilations).shouldHaveNoInteractions();
    }

    @Test
    void applyEraEnded_clearsTheErasBlockedAnnihilations() {
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.RESOLUTION)));

        applier.applyEraEnded(new EraEndedPayload(gameId, 2, 0, 3));

        then(blockedAnnihilations).should().deleteByGameIdAndEraNumber(gameId, 2);
    }

    @Test
    void applyChainLinkInvalidated_byAnAnnihilatedOutcome_clearsThePendingLinkAndKeepsLength() {
        var chainId = UUID.randomUUID();
        var link = new GameChain.PendingLink(UUID.randomUUID(), UUID.randomUUID());
        given(gameProjections.findByGameIdForUpdate(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)));
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 1, link)));

        applier.applyChainLinkInvalidated(new ChainLinkInvalidatedPayload(
                null,
                gameId,
                1,
                chainId,
                UUID.randomUUID(),
                link.eventId(),
                link.outcomeId(),
                1,
                io.github.temporalrift.asyncapi.timelineevents.GeneratedChannelContract.Cause.OUTCOME_ANNIHILATED));

        then(gameChains).should().save(gameId, new GameChain(gameId, chainId, ChainStatus.ACTIVE, 1));
    }
}
