package io.github.temporalrift.read.projection.application.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import io.github.temporalrift.read.projection.application.ProjectionRepositories;
import io.github.temporalrift.read.projection.domain.model.BlockedAnnihilation;
import io.github.temporalrift.read.projection.domain.model.ChainStatus;
import io.github.temporalrift.read.projection.domain.model.DeclarationOffer;
import io.github.temporalrift.read.projection.domain.model.DeclarationWindow;
import io.github.temporalrift.read.projection.domain.model.DetectedParadox;
import io.github.temporalrift.read.projection.domain.model.ForesightPreview;
import io.github.temporalrift.read.projection.domain.model.ForesightPreviewEvent;
import io.github.temporalrift.read.projection.domain.model.GameActiveEvent;
import io.github.temporalrift.read.projection.domain.model.GameChain;
import io.github.temporalrift.read.projection.domain.model.GamePlayer;
import io.github.temporalrift.read.projection.domain.model.GameProjection;
import io.github.temporalrift.read.projection.domain.model.HandCard;
import io.github.temporalrift.read.projection.domain.model.LastRoundSummary;
import io.github.temporalrift.read.projection.domain.model.MatchPoints;
import io.github.temporalrift.read.projection.domain.model.ParadoxType;
import io.github.temporalrift.read.projection.domain.model.PendingHandCard;
import io.github.temporalrift.read.projection.domain.model.PendingHandSelection;
import io.github.temporalrift.read.projection.domain.model.Phase;
import io.github.temporalrift.read.projection.domain.model.PlayerGameState;
import io.github.temporalrift.read.projection.domain.model.PlayerNotInGameException;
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
class GetPlayerGameStateQueryHandlerTest {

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

    private GetPlayerGameStateQueryHandler handler;

    private final UUID gameId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        handler = new GetPlayerGameStateQueryHandler(
                new ProjectionRepositories(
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
                        roundPlans),
                5);
    }

    private static SpecialAvailabilityReport availability(UUID gameId, UUID playerId, int eraNumber, int roundNumber) {
        return new SpecialAvailabilityReport(
                gameId,
                playerId,
                eraNumber,
                roundNumber,
                List.of(
                        new SpecialAvailability("ANNIHILATE", false, "NOT_ELIGIBLE_THIS_ROUND"),
                        new SpecialAvailability("CORRUPT", true, null),
                        new SpecialAvailability("CASCADE", true, null)));
    }

    private void givenParticipantInPhase(Phase phase, int eraNumber, Integer roundNumber) {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(
                        gameId, eraNumber, phase, List.of(), null, roundNumber, null, null, 0, null)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of(new GamePlayer(playerId, 0, true, null)));
    }

    private void givenTwoSlotParticipantInPhase(Phase phase, int eraNumber, Integer roundNumber) {
        givenParticipantInPhase(phase, eraNumber, roundNumber);
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(
                        new GameProjection(gameId, eraNumber, phase, List.of(), null, roundNumber, null, null, 0, null)
                                .pinActionMode(RoundActionMode.TWO_SLOT)));
    }

    @Test
    void futureRoundReadinessAndClosePreserveCurrentRoundView() {
        givenTwoSlotParticipantInPhase(Phase.ACTION_ROUND_3, 1, 3);
        var futureSummary = new LastRoundSummary(2, 1, List.of());
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(
                                gameId,
                                1,
                                Phase.ACTION_ROUND_3,
                                List.of(),
                                futureSummary,
                                3,
                                Instant.EPOCH,
                                null,
                                0,
                                null)
                        .pinActionMode(RoundActionMode.TWO_SLOT)));
        var other = UUID.randomUUID();
        var readiness = new RoundReadiness(gameId)
                .ready(1, 3, other)
                .ready(2, 1, playerId)
                .close(2, 1);
        given(roundPlans.findReadiness(gameId)).willReturn(Optional.of(readiness));
        var result = handler.get(gameId, playerId);
        assertThat(result.myRoundPlan()).isNotNull();
        assertThat(result.readyPlayerIds()).containsExactly(other);
        assertThat(result.actionRoundExpiresAt()).isEqualTo(Instant.EPOCH);
    }

    @Test
    void persistedSummaryFencesAnAlreadyClosedPlanEvenWithoutAProjectedClose() {
        givenTwoSlotParticipantInPhase(Phase.ACTION_ROUND_1, 1, 1);
        var summary = new LastRoundSummary(1, 1, List.of());
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(
                                gameId, 1, Phase.ACTION_ROUND_1, List.of(), summary, 1, Instant.EPOCH, null, 0, null)
                        .pinActionMode(RoundActionMode.TWO_SLOT)));
        given(roundPlans.findReadiness(gameId))
                .willReturn(Optional.of(new RoundReadiness(gameId).ready(1, 1, playerId)));
        var result = handler.get(gameId, playerId);
        assertThat(result.myRoundPlan()).isNull();
        assertThat(result.readyPlayerIds()).isNull();
        assertThat(result.actionRoundExpiresAt()).isNull();
    }

    @Test
    void twoSlotFixedDeclarationUsesOnlySpecialSlot() {
        givenTwoSlotParticipantInPhase(Phase.ACTION_ROUND_1, 1, 1);
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(
                        gameId,
                        playerId,
                        "ACTIVISTS",
                        List.of(new HandCard(UUID.randomUUID(), "PUSH")),
                        null,
                        null,
                        null)));
        given(roundPlans.findReadiness(gameId)).willReturn(Optional.of(new RoundReadiness(gameId)));
        var declaration = new PublicDeclaration(gameId, 1, playerId, "RALLY", UUID.randomUUID(), UUID.randomUUID());
        given(publicDeclarations.findByGameIdAndEraNumber(gameId, 1)).willReturn(List.of(declaration));
        given(specialAvailabilities.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(availability(gameId, playerId, 1, 1)));

        var view = handler.get(gameId, playerId);

        assertThat(view.myRoundPlan().cardAvailable()).isTrue();
        assertThat(view.myRoundPlan().specialAvailable()).isFalse();
        assertThat(view.myRoundPlan().declaration())
                .isEqualTo(new RoundPlan.Declaration(
                        DeclarationOffer.Mode.RALLY, declaration.targetEventId(), declaration.targetOutcomeId()));
        assertThat(view.readyPlayerIds()).isEmpty();
        assertThat(view.actionRoundProgress()).isNull();
    }

    @Test
    void twoSlotJamBlocksSpecialButAllowsCard() {
        givenTwoSlotParticipantInPhase(Phase.ACTION_ROUND_2, 1, 2);
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(
                        gameId, playerId, "WEAVERS", List.of(new HandCard(UUID.randomUUID(), "PUSH")), null, 1, 2)));
        given(roundPlans.findReadiness(gameId)).willReturn(Optional.of(new RoundReadiness(gameId)));
        given(specialAvailabilities.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(availability(gameId, playerId, 1, 2)));
        var plan = handler.get(gameId, playerId).myRoundPlan();
        assertThat(plan.cardAvailable()).isTrue();
        assertThat(plan.specialAvailable()).isFalse();
        assertThat(plan.declaration()).isNull();
    }

    @Test
    void twoSlotReadyWithoutPrivateReceiptLocksBothSlotsUntilReceiptArrives() {
        givenTwoSlotParticipantInPhase(Phase.ACTION_ROUND_2, 1, 2);
        given(roundPlans.findReadiness(gameId))
                .willReturn(Optional.of(new RoundReadiness(gameId).ready(1, 2, playerId)));
        var view = handler.get(gameId, playerId);
        assertThat(view.myRoundPlan()).isEqualTo(new RoundPlan.View(false, false, null, null, null, null));
        assertThat(view.readyPlayerIds()).containsExactly(playerId);
    }

    @Test
    void twoSlotCardEligibilityUsesPlayableCardsAndNeverAClosedRound() {
        givenTwoSlotParticipantInPhase(Phase.ACTION_ROUND_3, 5, 3);
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(
                        gameId,
                        playerId,
                        "WEAVERS",
                        List.of(
                                new HandCard(UUID.randomUUID(), "STALL"),
                                new HandCard(UUID.randomUUID(), "SCAN"),
                                new HandCard(UUID.randomUUID(), "STABILIZE")))));
        var readiness = new RoundReadiness(gameId);
        given(roundPlans.findReadiness(gameId)).willReturn(Optional.of(readiness), Optional.of(readiness.close(5, 3)));
        assertThat(handler.get(gameId, playerId).myRoundPlan().cardAvailable()).isFalse();
        var closed = handler.get(gameId, playerId);
        assertThat(closed.myRoundPlan()).isNull();
        assertThat(closed.readyPlayerIds()).isNull();
        assertThat(closed.actionRoundExpiresAt()).isNull();
    }

    @Test
    void get_actionRoundWithMatchingReport_returnsTheCallersSpecialsInFactOrder() {
        givenParticipantInPhase(Phase.ACTION_ROUND_1, 1, 1);
        var report = availability(gameId, playerId, 1, 1);
        given(specialAvailabilities.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.of(report));

        assertThat(handler.get(gameId, playerId).mySpecialAvailability()).isEqualTo(report.specials());
    }

    @Test
    void get_outsideAnActionRound_omitsTheAvailability() {
        givenParticipantInPhase(Phase.PARADOX_RESOLUTION, 1, 3);

        assertThat(handler.get(gameId, playerId).mySpecialAvailability()).isNull();
    }

    @Test
    void get_reportForAnotherRound_omitsTheAvailability() {
        givenParticipantInPhase(Phase.ACTION_ROUND_2, 1, 2);
        given(specialAvailabilities.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(availability(gameId, playerId, 1, 1)));

        assertThat(handler.get(gameId, playerId).mySpecialAvailability()).isNull();
    }

    @Test
    void get_reportForAnotherEra_omitsTheAvailability() {
        givenParticipantInPhase(Phase.ACTION_ROUND_1, 2, 1);
        given(specialAvailabilities.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(availability(gameId, playerId, 1, 1)));

        assertThat(handler.get(gameId, playerId).mySpecialAvailability()).isNull();
    }

    @Test
    void get_readsOnlyTheCallersReport() {
        givenParticipantInPhase(Phase.ACTION_ROUND_1, 1, 1);

        handler.get(gameId, playerId);

        Mockito.verify(specialAvailabilities).findByGameIdAndPlayerId(gameId, playerId);
        Mockito.verifyNoMoreInteractions(specialAvailabilities);
    }

    @Test
    void get_servesTheGamesVictoryRules() {
        givenParticipantInPhase(Phase.ACTION_ROUND_1, 1, 1);
        var rules = new VictoryRules(gameId, VictoryRules.StandingsFormat.ERA_PLACEMENT, List.of(3, 1), false, null);
        given(victoryRules.findByGameId(gameId)).willReturn(Optional.of(rules));

        assertThat(handler.get(gameId, playerId).victory()).isEqualTo(rules);
    }

    @Test
    void get_eraPlacement_servesZeroBeforeTheFirstStandingsAndTheStoredValueAfter() {
        givenParticipantInPhase(Phase.ACTION_ROUND_1, 2, 1);
        var placed = new GamePlayer(UUID.randomUUID(), 3, true, null).withMatchPoints(1, new MatchPoints(5, 2));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of(new GamePlayer(playerId, 0, true, null), placed));
        given(victoryRules.findByGameId(gameId))
                .willReturn(Optional.of(new VictoryRules(
                        gameId, VictoryRules.StandingsFormat.ERA_PLACEMENT, List.of(3, 1), false, null)));

        assertThat(handler.get(gameId, playerId).players())
                .extracting(GamePlayer::matchPoints)
                .containsExactly(MatchPoints.ZERO, new MatchPoints(5, 2));
    }

    @Test
    void get_totalRace_servesNoMatchPoints() {
        givenParticipantInPhase(Phase.ACTION_ROUND_1, 2, 1);
        given(gamePlayers.findByGameId(gameId))
                .willReturn(List.of(new GamePlayer(playerId, 0, true, null).withMatchPoints(1, new MatchPoints(2, 1))));
        given(victoryRules.findByGameId(gameId))
                .willReturn(Optional.of(new VictoryRules(gameId, VictoryRules.StandingsFormat.TOTAL, null, true, 30)));

        assertThat(handler.get(gameId, playerId).players())
                .extracting(GamePlayer::matchPoints)
                .containsOnlyNulls();
    }

    @Test
    void get_withoutVictoryRules_servesNone() {
        givenParticipantInPhase(Phase.ACTION_ROUND_1, 1, 1);
        given(gamePlayers.findByGameId(gameId))
                .willReturn(List.of(new GamePlayer(playerId, 0, true, null).withMatchPoints(1, new MatchPoints(2, 1))));

        var result = handler.get(gameId, playerId);
        assertThat(result.victory()).isNull();
        assertThat(result.players()).extracting(GamePlayer::matchPoints).containsOnlyNulls();
    }

    @Test
    void get_marksOnlyTheCallersBlockedAnnihilateOfThatRound() {
        givenParticipantInPhase(Phase.ACTION_ROUND_2, 2, 2);
        var blockedAnnihilate = special("ANNIHILATE", 1);
        var laterAnnihilate = special("ANNIHILATE", 2);
        given(playerSubmissions.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of(blockedAnnihilate, laterAnnihilate));
        given(blockedAnnihilations.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of(new BlockedAnnihilation(gameId, playerId, 2, 1)));

        var submissions = handler.get(gameId, playerId).mySubmissions();

        assertThat(submissions)
                .containsExactly(
                        blockedAnnihilate.withEffect(PlayerSubmission.Effect.BLOCKED_BY_CHAIN_PROTECTION),
                        laterAnnihilate);
    }

    private PlayerSubmission special(String specialAction, int roundNumber) {
        return new PlayerSubmission(
                gameId,
                playerId,
                2,
                roundNumber,
                PlayerSubmission.SubmissionWindow.ACTION,
                PlayerSubmission.SubmissionChoice.SPECIAL,
                null,
                specialAction,
                null);
    }

    @Test
    void get_participant_composesResultFromAllFourReadModels() {
        var hand = List.of(new HandCard(UUID.randomUUID(), "PUSH"));
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", hand)));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));
        var players = List.of(new GamePlayer(playerId, 7, true, null));
        given(gamePlayers.findByGameId(gameId)).willReturn(players);
        var activeEvents = List.<GameActiveEvent>of();
        given(gameActiveEvents.findByGameId(gameId)).willReturn(activeEvents);

        var result = handler.get(gameId, playerId);

        assertThat(result.gameId()).isEqualTo(gameId);
        assertThat(result.eraNumber()).isEqualTo(2);
        assertThat(result.phase()).isEqualTo(Phase.ACTION_ROUND_1);
        assertThat(result.myFaction()).isEqualTo("ERASERS");
        assertThat(result.myHand()).isEqualTo(hand);
        assertThat(result.myScore()).isEqualTo(7);
        assertThat(result.players()).isEqualTo(players);
        assertThat(result.activeEvents()).isEqualTo(activeEvents);
        assertThat(result.lastRoundSummary()).isNull();
        assertThat(result.chain()).isNull();
    }

    @Test
    void get_participantIncludesTheGameWideCascadedEvents() {
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(
                        gameId,
                        2,
                        Phase.ACTION_ROUND_1,
                        List.of(),
                        null,
                        null,
                        null,
                        null,
                        0,
                        null,
                        List.of(),
                        List.of(firstEventId, secondEventId),
                        null)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        given(revealedProbabilityIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedInfluenceIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedHandCardIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(gameChains.findByGameId(gameId)).willReturn(Optional.empty());

        var result = handler.get(gameId, playerId);

        assertThat(result.chain()).isNull();
        assertThat(result.cascadedEventIds()).containsExactly(firstEventId, secondEventId);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = 7L)
    void pendingTargetVisibilityTracksTheGameEraWithoutReplayingTheThread(Long revision) {
        var target = new GameChain.PendingLink(UUID.randomUUID(), UUID.randomUUID(), 2);
        var chain = new GameChain(
                gameId, UUID.randomUUID(), ChainStatus.ACTIVE, 1, target, List.of(UUID.randomUUID()), revision);
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        var historical = chain.withPendingLink(new GameChain.PendingLink(target.eventId(), target.outcomeId()));
        assertThat(historical.visibleIn(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)))
                .isEqualTo(chain.withPendingLink(null));
        given(gameChains.findByGameId(gameId)).willReturn(Optional.of(chain));
        given(gameProjections.findByGameId(gameId))
                .willReturn(
                        Optional.of(new GameProjection(gameId, 1, Phase.ACTION_ROUND_1)),
                        Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)),
                        Optional.of(new GameProjection(gameId, 2, Phase.ERA_END)),
                        Optional.of(new GameProjection(gameId, 3, Phase.ACTION_ROUND_1)));
        assertThat(handler.get(gameId, playerId).chain()).isEqualTo(chain.withPendingLink(null));
        assertThat(handler.get(gameId, playerId).chain()).isEqualTo(chain);
        assertThat(handler.get(gameId, playerId).chain()).isEqualTo(chain.withPendingLink(null));
        assertThat(handler.get(gameId, playerId).chain()).isEqualTo(chain.withPendingLink(null));
    }

    @Test
    void get_participantIncludesTheGameWideChainState() {
        var chainId = UUID.randomUUID();
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        given(revealedProbabilityIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedInfluenceIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedHandCardIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(gameChains.findByGameId(gameId))
                .willReturn(Optional.of(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2)));

        var result = handler.get(gameId, playerId);

        assertThat(result.chain()).isEqualTo(new GameChain(gameId, chainId, ChainStatus.ACTIVE, 2));
    }

    @Test
    void get_participantIncludesTheGameWideLastRoundSummary() {
        var summary =
                new LastRoundSummary(2, 2, List.of(new RoundActionSummary(playerId, "INFORMATION", "CARD", false)));
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_2, List.of(), summary)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        given(revealedProbabilityIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedInfluenceIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedHandCardIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());

        var result = handler.get(gameId, playerId);

        assertThat(result.lastRoundSummary()).isEqualTo(summary);
    }

    @Test
    void get_activeEra_includesOnlyRequestingPlayersCurrentEraIntel() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_2)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        var intel = new RevealedProbabilityIntel(
                gameId,
                playerId,
                2,
                UUID.randomUUID(),
                2,
                List.of(new RevealedProbabilityOutcome(UUID.randomUUID(), 50, false, false)));
        given(revealedProbabilityIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of(intel));
        given(revealedInfluenceIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedHandCardIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());

        var result = handler.get(gameId, playerId);

        assertThat(result.myRevealedIntel()).containsExactly(intel);
    }

    @Test
    void get_activeEra_includesTracedInfluenceAlongsideProbabilityIntel() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_2)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        given(revealedProbabilityIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        var influence =
                new RevealedInfluenceIntel(gameId, playerId, 2, UUID.randomUUID(), 2, List.of(UUID.randomUUID()));
        given(revealedInfluenceIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of(influence));
        given(revealedHandCardIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());

        var result = handler.get(gameId, playerId);

        assertThat(result.myRevealedIntel()).containsExactly(influence);
    }

    @Test
    void get_activeEra_includesInterceptedHandCardsAlongsideOtherIntel() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_2)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        given(revealedProbabilityIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedInfluenceIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        var intercepted = new RevealedHandCardIntel(
                gameId,
                playerId,
                2,
                UUID.randomUUID(),
                1,
                List.of(new RevealedHandCard(UUID.randomUUID(), "SWING", "III")));
        given(revealedHandCardIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of(intercepted));

        var result = handler.get(gameId, playerId);

        assertThat(result.myRevealedIntel()).containsExactly(intercepted);
    }

    @Test
    void get_endedEra_hidesIntelWithoutQueryingTheIntelRepository() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ERA_END)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());

        var result = handler.get(gameId, playerId);

        assertThat(result.myRevealedIntel()).isEmpty();
        then(revealedProbabilityIntel).shouldHaveNoInteractions();
        then(revealedInfluenceIntel).shouldHaveNoInteractions();
        then(revealedHandCardIntel).shouldHaveNoInteractions();
        then(foresightPreviews).shouldHaveNoInteractions();
        assertThat(result.myForesightPreview()).isNull();
    }

    @Test
    void get_activeEra_includesOnlyTheRequestingPlayersCurrentEraForesightPreview() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "PROPHETS", List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_2)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        var preview = new ForesightPreview(
                gameId, playerId, 2, 3, List.of(new ForesightPreviewEvent(UUID.randomUUID(), "Rise", List.of())), null);
        given(foresightPreviews.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(Optional.of(preview));

        var result = handler.get(gameId, playerId);

        assertThat(result.myForesightPreview()).isEqualTo(preview);
    }

    @Test
    void get_participantWithoutAForesightPreview_hasNone() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_2)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        given(foresightPreviews.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(Optional.empty());

        var result = handler.get(gameId, playerId);

        assertThat(result.myForesightPreview()).isNull();
    }

    @Test
    void get_playerCurrentlyJammed_includesTheirJammedUntilRound() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of(), null, 2, 3)));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_2)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        given(revealedProbabilityIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedInfluenceIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedHandCardIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());

        var result = handler.get(gameId, playerId);

        assertThat(result.myJammedUntilRound()).isEqualTo(3);
    }

    @Test
    void get_jamFromAPastRound_isNull() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of(), null, 2, 1)));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_3)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        given(revealedProbabilityIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedInfluenceIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());
        given(revealedHandCardIntel.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of());

        var result = handler.get(gameId, playerId);

        assertThat(result.myJammedUntilRound()).isNull();
    }

    @Test
    void get_nonParticipant_throwsPlayerNotInGame() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> handler.get(gameId, playerId)).isInstanceOf(PlayerNotInGameException.class);
    }

    @Test
    void get_midRound_populatesRecoverableCoordinatesDeadlinesAndPublicState() {
        var roundExpiry = Instant.parse("2026-09-16T00:01:00Z");
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(
                        gameId,
                        2,
                        Phase.ACTION_ROUND_2,
                        List.of(),
                        null,
                        2,
                        roundExpiry,
                        null,
                        41,
                        Instant.parse("2026-09-16T00:00:00Z"))));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        var band = new PublicBand(gameId, 2, UUID.randomUUID(), 2, List.of());
        given(publicBands.findByGameIdAndEraNumber(gameId, 2)).willReturn(List.of(band));
        var submission = new PlayerSubmission(
                gameId,
                playerId,
                2,
                1,
                PlayerSubmission.SubmissionWindow.ACTION,
                PlayerSubmission.SubmissionChoice.CARD,
                new PlayerSubmission.SubmittedCard(UUID.randomUUID(), "PUSH", "I", null),
                null,
                null);
        given(playerSubmissions.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(List.of(submission));

        var result = handler.get(gameId, playerId);

        assertThat(result.revision()).isEqualTo(41);
        assertThat(result.lastUpdatedAt()).isEqualTo(Instant.parse("2026-09-16T00:00:00Z"));
        assertThat(result.roundNumber()).isEqualTo(2);
        assertThat(result.handSelectionExpiresAt()).isNull();
        assertThat(result.actionRoundExpiresAt()).isEqualTo(roundExpiry);
        assertThat(result.paradoxResolutionExpiresAt()).isNull();
        assertThat(result.declarationOpen()).isFalse();
        assertThat(result.paradoxOpen()).isFalse();
        assertThat(result.publicBands()).containsExactly(band);
        assertThat(result.mySubmissions()).containsExactly(submission);
        assertThat(result.terminalResult()).isNull();
    }

    @Test
    void get_openActionRound_countsOnePlayerOnceAndTwoPendingPlayers() {
        var second = UUID.randomUUID();
        var third = UUID.randomUUID();
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(
                        new GameProjection(gameId, 1, Phase.ACTION_ROUND_1, List.of(), null, 1, null, null, 0, null)));
        given(gamePlayers.findByGameId(gameId))
                .willReturn(List.of(
                        new GamePlayer(playerId, 0, true, null),
                        new GamePlayer(second, 0, true, null),
                        new GamePlayer(third, 0, true, null)));
        given(playerSubmissions.findSubmittedPlayerIds(gameId, 1, PlayerSubmission.SubmissionWindow.ACTION, 1))
                .willReturn(List.of(playerId, playerId));

        var result = handler.get(gameId, playerId);

        assertThat(result.actionRoundProgress().submittedCount()).isEqualTo(1);
        assertThat(result.actionRoundProgress().totalPlayers()).isEqualTo(3);
        assertThat(result.actionRoundProgress().pendingPlayerIds()).containsExactly(second, third);
        assertThat(result.paradoxResolutionProgress()).isNull();
    }

    @Test
    void get_paradoxOffer_isCallerScopedAndDisappearsAfterPass() {
        var affected = UUID.randomUUID();
        var card = new ResolutionCardOffer.Card(UUID.randomUUID(), "STABILIZE", "I");
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(
                        gameId,
                        1,
                        Phase.PARADOX_RESOLUTION,
                        List.of(UUID.randomUUID()),
                        null,
                        3,
                        null,
                        Instant.EPOCH.plusSeconds(60),
                        0,
                        null,
                        List.of(affected),
                        List.of(),
                        null)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of(new GamePlayer(playerId, 0, true, null)));
        given(playerSubmissions.findSubmittedPlayerIds(
                        gameId, 1, PlayerSubmission.SubmissionWindow.PARADOX_RESOLUTION, null))
                .willReturn(List.of());
        given(playerSubmissions.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 1))
                .willReturn(
                        List.of(),
                        List.of(new PlayerSubmission(
                                gameId,
                                playerId,
                                1,
                                null,
                                PlayerSubmission.SubmissionWindow.PARADOX_RESOLUTION,
                                PlayerSubmission.SubmissionChoice.PASS,
                                null,
                                null,
                                null)));
        given(resolutionCardOffers.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 1))
                .willReturn(Optional.of(new ResolutionCardOffer(gameId, playerId, 1, List.of(card))));

        var before = handler.get(gameId, playerId);
        var after = handler.get(gameId, playerId);

        assertThat(before.affectedEventIds()).containsExactly(affected);
        assertThat(before.myEligibleResolutionCards()).containsExactly(card);
        assertThat(after.myEligibleResolutionCards()).isNull();
        assertThat(after.mySubmissions())
                .singleElement()
                .extracting(PlayerSubmission::choice)
                .isEqualTo(PlayerSubmission.SubmissionChoice.PASS);
    }

    @Test
    void get_openParadoxPhase_listsDetectedDetailForPendingParadoxesInPhaseOrder() {
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var undetected = UUID.randomUUID();
        var firstDetail = new DetectedParadox(
                gameId, 1, first, ParadoxType.DEAD_HEAT, UUID.randomUUID(), List.of(UUID.randomUUID()));
        var secondDetail = new DetectedParadox(
                gameId, 1, second, ParadoxType.CHAIN_CONFLICT, UUID.randomUUID(), List.of(UUID.randomUUID()));
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(
                        new GameProjection(gameId, 1, Phase.PARADOX_RESOLUTION, List.of(second, undetected, first))));
        given(detectedParadoxes.findByGameIdAndParadoxIds(gameId, List.of(second, undetected, first)))
                .willReturn(List.of(firstDetail, secondDetail));

        var result = handler.get(gameId, playerId);

        assertThat(result.openParadoxes()).containsExactly(secondDetail, firstDetail);
    }

    @Test
    void get_noOpenParadoxPhase_listsNoParadoxesWithoutQueryingDetail() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, null, List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 1, Phase.RESOLUTION)));

        var result = handler.get(gameId, playerId);

        assertThat(result.openParadoxes()).isEmpty();
        then(detectedParadoxes).shouldHaveNoInteractions();
    }

    @Test
    void get_outsidePlayablePhases_hidesRoundAndDeadlines() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ERA_START)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());

        var result = handler.get(gameId, playerId);

        assertThat(result.phase()).isEqualTo(Phase.ERA_START);
        assertThat(result.roundNumber()).isNull();
        assertThat(result.actionRoundExpiresAt()).isNull();
        assertThat(result.paradoxResolutionExpiresAt()).isNull();
        assertThat(result.declarationOpen()).isFalse();
        assertThat(result.declarationExpiresAt()).isNull();
        assertThat(result.myEligibleDeclarationModes()).isNull();
    }

    @Test
    void get_openDeclarationWindow_servesTheSharedDeadlineAndOnlyTheCallersOffer() {
        var expiresAt = Instant.parse("2030-01-01T10:00:30Z");
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ACTIVISTS", List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ERA_START)));
        given(declarationWindows.findByGameIdAndEraNumber(gameId, 2))
                .willReturn(Optional.of(new DeclarationWindow(gameId, 2, expiresAt)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of(new GamePlayer(playerId, 0, true, null)));
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        given(declarationOffers.findByGameIdAndPlayerIdAndEraNumber(gameId, playerId, 2))
                .willReturn(
                        Optional.of(new DeclarationOffer(gameId, playerId, 2, List.of(DeclarationOffer.Mode.RALLY))));

        var result = handler.get(gameId, playerId);

        assertThat(result.declarationOpen()).isTrue();
        assertThat(result.declarationExpiresAt()).isEqualTo(expiresAt);
        assertThat(result.myEligibleDeclarationModes()).containsExactly(DeclarationOffer.Mode.RALLY);
    }

    @Test
    void get_withoutDeclarationWindowFact_reportsClosedWindow() {
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ACTIVISTS", List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ACTION_ROUND_1)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());

        var result = handler.get(gameId, playerId);

        assertThat(result.declarationOpen()).isFalse();
        assertThat(result.declarationExpiresAt()).isNull();
        assertThat(result.myEligibleDeclarationModes()).isNull();
        then(declarationWindows).should().findByGameIdAndEraNumber(gameId, 2);
    }

    @Test
    void get_pendingHandSelectionAtEraStart_reportsHandSelectionPhase() {
        var expiresAt = Instant.parse("2026-01-01T00:01:00Z");
        var pending =
                new PendingHandSelection(List.of(new PendingHandCard(UUID.randomUUID(), "PUSH", "I", 1)), expiresAt);
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of(), pending)));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.ERA_START)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());

        var result = handler.get(gameId, playerId);

        assertThat(result.phase()).isEqualTo(Phase.HAND_SELECTION);
        assertThat(result.pendingHandSelection()).isEqualTo(pending);
        assertThat(result.handSelectionExpiresAt()).isEqualTo(expiresAt);
        assertThat(result.declarationOpen()).isFalse();
        assertThat(result.declarationExpiresAt()).isNull();
        assertThat(result.myEligibleDeclarationModes()).isNull();
    }

    @Test
    void get_endedEraPlacement_usesFinalScoresForEverySeatWithAResult() {
        givenParticipantInPhase(Phase.GAME_ENDED, 2, null);
        var secondPlayer = UUID.randomUUID();
        var thirdPlayer = UUID.randomUUID();
        var fourthPlayer = UUID.randomUUID();
        given(gamePlayers.findByGameId(gameId))
                .willReturn(List.of(
                        new GamePlayer(playerId, 8, true, null).withMatchPoints(1, new MatchPoints(1, 1)),
                        new GamePlayer(secondPlayer, 6, true, null),
                        new GamePlayer(thirdPlayer, 5, true, null).withMatchPoints(1, new MatchPoints(1, 2)),
                        new GamePlayer(fourthPlayer, 4, true, null).withMatchPoints(1, new MatchPoints(1, 1))));
        given(victoryRules.findByGameId(gameId))
                .willReturn(Optional.of(new VictoryRules(
                        gameId, VictoryRules.StandingsFormat.ERA_PLACEMENT, List.of(3, 1), false, null)));
        var terminal = new TerminalResult(
                gameId,
                "ERA_LIMIT_REACHED",
                List.of(),
                List.of(
                        new TerminalResult.TerminalScore(secondPlayer, "WEAVERS", 6, new MatchPoints(3, 2)),
                        new TerminalResult.TerminalScore(playerId, "ERASERS", 8, new MatchPoints(5, 2)),
                        new TerminalResult.TerminalScore(thirdPlayer, "PROPHETS", 5)));
        given(terminalResults.findByGameId(gameId)).willReturn(Optional.of(terminal));

        var result = handler.get(gameId, playerId);

        assertThat(result.players())
                .extracting(GamePlayer::matchPoints, GamePlayer::matchPointsEra)
                .containsExactly(
                        tuple(new MatchPoints(5, 2), null),
                        tuple(new MatchPoints(3, 2), null),
                        tuple(null, null),
                        tuple(null, null));
        assertThat(result.terminalResult()).isEqualTo(terminal);
    }

    @Test
    void get_endedGame_exposesTerminalResultOnlyThen() {
        var terminal = new TerminalResult(gameId, "WIN_CONDITION_MET", List.of(), List.of());
        given(playerGameStates.findByGameIdAndPlayerId(gameId, playerId))
                .willReturn(Optional.of(new PlayerGameState(gameId, playerId, "ERASERS", List.of())));
        given(gameProjections.findByGameId(gameId))
                .willReturn(Optional.of(new GameProjection(gameId, 2, Phase.GAME_ENDED)));
        given(gamePlayers.findByGameId(gameId)).willReturn(List.of());
        given(gameActiveEvents.findByGameId(gameId)).willReturn(List.of());
        given(terminalResults.findByGameId(gameId)).willReturn(Optional.of(terminal));

        var result = handler.get(gameId, playerId);

        assertThat(result.terminalResult()).isEqualTo(terminal);
        assertThat(result.publicBands()).isEmpty();
        assertThat(result.mySubmissions()).isEmpty();
    }
}
