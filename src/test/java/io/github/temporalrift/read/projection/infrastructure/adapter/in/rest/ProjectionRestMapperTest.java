package io.github.temporalrift.read.projection.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.temporalrift.read.projection.application.port.in.GetGameHistoryUseCase;
import io.github.temporalrift.read.projection.application.port.in.GetPlayerGameStateUseCase;
import io.github.temporalrift.read.projection.domain.model.CarryOverState;
import io.github.temporalrift.read.projection.domain.model.ChainStatus;
import io.github.temporalrift.read.projection.domain.model.DealtCard;
import io.github.temporalrift.read.projection.domain.model.DeclarationOffer;
import io.github.temporalrift.read.projection.domain.model.DetectedParadox;
import io.github.temporalrift.read.projection.domain.model.EventOutcome;
import io.github.temporalrift.read.projection.domain.model.ExposeFact;
import io.github.temporalrift.read.projection.domain.model.ForesightPreview;
import io.github.temporalrift.read.projection.domain.model.ForesightPreviewEvent;
import io.github.temporalrift.read.projection.domain.model.ForesightPreviewOutcome;
import io.github.temporalrift.read.projection.domain.model.GameActiveEvent;
import io.github.temporalrift.read.projection.domain.model.GameChain;
import io.github.temporalrift.read.projection.domain.model.GamePlayer;
import io.github.temporalrift.read.projection.domain.model.HandCard;
import io.github.temporalrift.read.projection.domain.model.LastRoundSummary;
import io.github.temporalrift.read.projection.domain.model.ParadoxType;
import io.github.temporalrift.read.projection.domain.model.PendingHandCard;
import io.github.temporalrift.read.projection.domain.model.PendingHandSelection;
import io.github.temporalrift.read.projection.domain.model.Phase;
import io.github.temporalrift.read.projection.domain.model.PlayerSubmission;
import io.github.temporalrift.read.projection.domain.model.PublicBand;
import io.github.temporalrift.read.projection.domain.model.PublicDeclaration;
import io.github.temporalrift.read.projection.domain.model.RevealedHandCard;
import io.github.temporalrift.read.projection.domain.model.RevealedHandCardIntel;
import io.github.temporalrift.read.projection.domain.model.RevealedInfluenceIntel;
import io.github.temporalrift.read.projection.domain.model.RevealedProbabilityIntel;
import io.github.temporalrift.read.projection.domain.model.RevealedProbabilityOutcome;
import io.github.temporalrift.read.projection.domain.model.RoundActionSummary;
import io.github.temporalrift.read.projection.domain.model.TerminalResult;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.ActionFamily;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.ActivistDeclarationMode;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.CardCategory;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.CardGrade;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.CardType;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.Faction;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.FinalScore;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.GameResult;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.GameWinner;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.PlayerGameStateResponse;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.PlayerInGame;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.WinCondition;

class ProjectionRestMapperTest {

    private static final UUID GAME_ID = UUID.randomUUID();

    private static PlayerGameStateResponse toResponse(GetPlayerGameStateUseCase.Result result) {
        return ProjectionRestMapper.toResponse(result, 5);
    }

    private static PlayerGameStateResponse toResponse(GetPlayerGameStateUseCase.Result result, int maxEras) {
        return ProjectionRestMapper.toResponse(result, maxEras);
    }

    @Test
    void toResponse_omitsEligibleCardsOutsideAnOpenOffer() {
        var response = toResponse(resultWithHand(Phase.ACTION_ROUND_1, 1, List.of()));

        assertThat(response.getMyEligibleResolutionCards()).isNull();
    }

    @Test
    void toResponse_mapsVictoryThresholdAndOmitsTheRetiredTopLevelField() {
        var victory = new io.github.temporalrift.read.projection.domain.model.VictoryRules(
                GAME_ID,
                io.github.temporalrift.read.projection.domain.model.VictoryRules.StandingsFormat.TOTAL,
                null,
                true,
                20);
        var result = resultWithStandings(List.of(), List.of(), victory);

        var response = toResponse(result);

        assertThat(response.getVictory().getWinScoreThreshold()).isEqualTo(20);
    }

    @ParameterizedTest
    @CsvSource({
        "TRACE, ACTION_ROUND_1, 1, false",
        "TRACE, ACTION_ROUND_1, 2, true",
        "JAM, ACTION_ROUND_3, 2, false",
        "SCAN, ACTION_ROUND_3, 2, false",
        "INTERCEPT, ACTION_ROUND_3, 2, false",
        "JAM, ACTION_ROUND_1, 2, true",
        "JAM, ACTION_ROUND_2, 2, true",
        "STABILIZE, ACTION_ROUND_1, 2, false",
        "STABILIZE, ACTION_ROUND_2, 2, false",
        "STABILIZE, ACTION_ROUND_3, 2, false",
        "DETONATE, ACTION_ROUND_1, 2, false",
        "STALL, ACTION_ROUND_1, 4, true",
        "STALL, ACTION_ROUND_1, 5, false",
        "STALL, ACTION_ROUND_3, 5, false",
        "PUSH, ACTION_ROUND_1, 1, true",
        "PUSH, ACTION_ROUND_3, 2, true",
        "PUSH, PARADOX_RESOLUTION, 2, true"
    })
    void toResponse_setsIsPlayableThisRoundPerGddTable(String cardType, Phase phase, int eraNumber, boolean expected) {
        var card = new HandCard(UUID.randomUUID(), cardType);
        var result = resultWithHand(phase, eraNumber, List.of(card));

        var response = toResponse(result);

        assertThat(response.getMyHand())
                .singleElement()
                .satisfies(handCard ->
                        assertThat(handCard.getIsPlayableThisRound()).isEqualTo(expected));
    }

    @Test
    void toResponse_flagFlipsAsPhaseAdvancesWithoutANewHand() {
        var card = new HandCard(UUID.randomUUID(), "SCAN");
        var round2 = toResponse(resultWithHand(Phase.ACTION_ROUND_2, 1, List.of(card)));
        var round3 = toResponse(resultWithHand(Phase.ACTION_ROUND_3, 1, List.of(card)));

        assertThat(round2.getMyHand().getFirst().getIsPlayableThisRound()).isTrue();
        assertThat(round3.getMyHand().getFirst().getIsPlayableThisRound()).isFalse();
    }

    @Test
    void toResponse_marksStallUnavailableAtConfiguredFinalEra() {
        var card = new HandCard(UUID.randomUUID(), "STALL");

        var beforeFinalEra = toResponse(resultWithHand(Phase.ACTION_ROUND_2, 1, List.of(card)), 2);
        var finalEra = toResponse(resultWithHand(Phase.ACTION_ROUND_2, 2, List.of(card)), 2);

        assertThat(beforeFinalEra.getMyHand().getFirst().getIsPlayableThisRound())
                .isTrue();
        assertThat(finalEra.getMyHand().getFirst().getIsPlayableThisRound()).isFalse();
    }

    @Test
    void toResponse_alwaysMapsProbabilityIntelAsAList() {
        var eventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        var intel = new RevealedProbabilityIntel(
                GAME_ID,
                UUID.randomUUID(),
                2,
                eventId,
                2,
                List.of(new RevealedProbabilityOutcome(outcomeId, 60, false, true)));
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID, 2, Phase.ACTION_ROUND_2, "ERASERS", List.of(), null, List.of(intel), 0, List.of(), List.of());

        var response = toResponse(result);

        assertThat(response.getMyRevealedIntel()).singleElement().satisfies(revealed -> {
            assertThat(revealed.getKind().getValue()).isEqualTo("PROBABILITY");
            assertThat(revealed.getObservedInRound()).isEqualTo(2);
            assertThat(revealed.getEventId()).isEqualTo(eventId);
            assertThat(revealed.getOutcomes()).singleElement().satisfies(outcome -> {
                assertThat(outcome.getOutcomeId()).isEqualTo(outcomeId);
                assertThat(outcome.getProbability()).isEqualTo(60);
                assertThat(outcome.getIsAnnihilated()).isFalse();
                assertThat(outcome.getIsSealed()).isTrue();
            });
        });
    }

    @Test
    void toResponse_noIntelStillMapsAnEmptyList() {
        var response = toResponse(resultWithHand(Phase.ACTION_ROUND_2, 2, List.of()));

        assertThat(response.getMyRevealedIntel()).isEmpty();
    }

    @Test
    void toResponse_mapsInfluenceIntelWithItsInfluencers() {
        var eventId = UUID.randomUUID();
        var influencerOne = UUID.randomUUID();
        var influencerTwo = UUID.randomUUID();
        var intel = new RevealedInfluenceIntel(
                GAME_ID, UUID.randomUUID(), 2, eventId, 2, List.of(influencerOne, influencerTwo));
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID, 2, Phase.ACTION_ROUND_2, "ERASERS", List.of(), null, List.of(intel), 0, List.of(), List.of());

        var response = toResponse(result);

        assertThat(response.getMyRevealedIntel()).singleElement().satisfies(revealed -> {
            assertThat(revealed.getKind().getValue()).isEqualTo("INFLUENCE");
            assertThat(revealed.getObservedInRound()).isEqualTo(2);
            assertThat(revealed.getEventId()).isEqualTo(eventId);
            assertThat(revealed.getInfluencerPlayerIds()).containsExactlyInAnyOrder(influencerOne, influencerTwo);
        });
    }

    @Test
    void toResponse_mapsHandCardIntelWithItsTargetAndCards() {
        var targetPlayerId = UUID.randomUUID();
        var cardInstanceId = UUID.randomUUID();
        var intel = new RevealedHandCardIntel(
                GAME_ID,
                UUID.randomUUID(),
                2,
                targetPlayerId,
                1,
                List.of(new RevealedHandCard(cardInstanceId, "SWING", "III")));
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID, 2, Phase.ACTION_ROUND_2, "ERASERS", List.of(), null, List.of(intel), 0, List.of(), List.of());

        var response = toResponse(result);

        assertThat(response.getMyRevealedIntel()).singleElement().satisfies(revealed -> {
            assertThat(revealed.getKind().getValue()).isEqualTo("HAND_CARD");
            assertThat(revealed.getObservedInRound()).isEqualTo(1);
            assertThat(revealed.getEventId()).isEqualTo(targetPlayerId);
            assertThat(revealed.getTargetPlayerId()).isEqualTo(targetPlayerId);
            assertThat(revealed.getRevealedCards()).singleElement().satisfies(card -> {
                assertThat(card.getCardInstanceId()).isEqualTo(cardInstanceId);
                assertThat(card.getCardType().name()).isEqualTo("SWING");
                assertThat(card.getGrade().getValue()).isEqualTo("III");
            });
        });
    }

    @Test
    void toResponse_mapsEmptyHandCardIntelAsEmptyList() {
        var targetPlayerId = UUID.randomUUID();
        var intel = new RevealedHandCardIntel(GAME_ID, UUID.randomUUID(), 2, targetPlayerId, 1, List.of());
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID, 2, Phase.ACTION_ROUND_2, "ERASERS", List.of(), null, List.of(intel), 0, List.of(), List.of());

        var response = toResponse(result);

        assertThat(response.getMyRevealedIntel()).singleElement().satisfies(revealed -> {
            assertThat(revealed.getKind().getValue()).isEqualTo("HAND_CARD");
            assertThat(revealed.getRevealedCards()).isEmpty();
        });
    }

    @Test
    void toResponse_mapsEmptyInfluenceIntelAsEmptyList() {
        var eventId = UUID.randomUUID();
        var intel = new RevealedInfluenceIntel(GAME_ID, UUID.randomUUID(), 2, eventId, 1, List.of());
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID, 2, Phase.ACTION_ROUND_2, "ERASERS", List.of(), null, List.of(intel), 0, List.of(), List.of());

        var response = toResponse(result);

        assertThat(response.getMyRevealedIntel()).singleElement().satisfies(revealed -> {
            assertThat(revealed.getKind().getValue()).isEqualTo("INFLUENCE");
            assertThat(revealed.getInfluencerPlayerIds()).isEmpty();
        });
    }

    @ParameterizedTest
    @CsvSource({
        "ERASERS, ANNIHILATE, CORRUPT, CASCADE",
        "PROPHETS, FORESIGHT, SEAL, FULFILLMENT",
        "REVISIONISTS, REWRITE, MIMIC, OBSCURE",
        "WEAVERS, THREAD, TAPESTRY, REWEAVE",
        "ACTIVISTS, RALLY, EXPOSE, MOMENTUM"
    })
    void toResponse_setsMySpecialActionsPerFactionPerGddTable(
            String faction, String first, String second, String third) {
        var result = resultWithFaction(faction);

        var response = toResponse(result);

        assertThat(response.getMySpecialActions().stream().map(Enum::name)).containsExactly(first, second, third);
    }

    @Test
    void toResponse_nullFactionYieldsEmptyMySpecialActions() {
        var response = toResponse(resultWithFaction(null));

        assertThat(response.getMySpecialActions()).isEmpty();
    }

    @Test
    void toResponse_mapsThePublicLastRoundSummary() {
        var playerId = UUID.randomUUID();
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_2,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(),
                new LastRoundSummary(
                        2,
                        2,
                        List.of(
                                new RoundActionSummary(playerId, "INFORMATION", "CARD", false),
                                new RoundActionSummary(UUID.randomUUID(), null, "SPECIAL", false),
                                new RoundActionSummary(UUID.randomUUID(), "UNKNOWN", "UNKNOWN", true),
                                new RoundActionSummary(UUID.randomUUID(), null, null, true))),
                null,
                null);

        var response = toResponse(result);

        assertThat(response.getLastRoundSummary()).satisfies(summary -> {
            assertThat(summary.getRoundNumber()).isEqualTo(2);
            assertThat(summary.getActionSummaries())
                    .satisfiesExactly(
                            action -> {
                                assertThat(action.getPlayerId()).isEqualTo(playerId);
                                assertThat(action.getActionCategory()).isEqualTo(CardCategory.INFORMATION);
                                assertThat(action.getActionFamily()).isEqualTo(ActionFamily.CARD);
                                assertThat(action.getSkipped()).isFalse();
                            },
                            action -> {
                                assertThat(action.getActionCategory()).isNull();
                                assertThat(action.getActionFamily()).isEqualTo(ActionFamily.SPECIAL);
                                assertThat(action.getSkipped()).isFalse();
                            },
                            action -> {
                                assertThat(action.getActionCategory()).isNull();
                                assertThat(action.getActionFamily()).isNull();
                                assertThat(action.getSkipped()).isTrue();
                            },
                            action -> {
                                assertThat(action.getActionCategory()).isNull();
                                assertThat(action.getActionFamily()).isNull();
                                assertThat(action.getSkipped()).isTrue();
                            });
        });
    }

    @Test
    void toResponse_mapsMyJammedUntilRound() {
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_2,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(),
                null,
                3,
                null);

        var response = toResponse(result);

        assertThat(response.getMyJammedUntilRound()).isEqualTo(3);
    }

    @Test
    void toResponse_nullJammedUntilRoundMapsToNull() {
        var response = toResponse(resultWithHand(Phase.ACTION_ROUND_2, 2, List.of()));

        assertThat(response.getMyJammedUntilRound()).isNull();
    }

    @Test
    void toResponse_mapsChainStatusAndLength() {
        var chainId = UUID.randomUUID();
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_2,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(),
                null,
                null,
                new GameChain(GAME_ID, chainId, ChainStatus.ACTIVE, 2));

        var response = toResponse(result);

        assertThat(response.getChain()).satisfies(chain -> {
            assertThat(chain.getStatus().getValue()).isEqualTo("ACTIVE");
            assertThat(chain.getLength()).isEqualTo(2);
        });
    }

    @Test
    void toResponse_mapsThePendingChainLinkWhenThereIsOne() {
        var chainId = UUID.randomUUID();
        var link = new GameChain.PendingLink(UUID.randomUUID(), UUID.randomUUID());
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_2,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(),
                null,
                null,
                new GameChain(GAME_ID, chainId, ChainStatus.ACTIVE, 2, link));

        var response = toResponse(result);

        assertThat(response.getChain().getPendingLink()).satisfies(pending -> {
            assertThat(pending.getEventId()).isEqualTo(link.eventId());
            assertThat(pending.getOutcomeId()).isEqualTo(link.outcomeId());
        });
    }

    @Test
    void toResponse_aChainWithoutAPendingLinkOmitsIt() {
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_2,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(),
                null,
                null,
                new GameChain(GAME_ID, UUID.randomUUID(), ChainStatus.ACTIVE, 2));

        assertThat(toResponse(result).getChain().getPendingLink()).isNull();
    }

    @Test
    void toResponse_mapsConfirmedChainLinkEventsInLinkOrder() {
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_2,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(),
                null,
                null,
                new GameChain(GAME_ID, UUID.randomUUID(), ChainStatus.ACTIVE, 2, List.of(firstEventId, secondEventId)));

        assertThat(toResponse(result).getChain().getConfirmedEventIds()).containsExactly(firstEventId, secondEventId);
    }

    @Test
    void toResponse_mapsCascadedEventsInFirstCascadeOrder() {
        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_2,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(),
                null,
                null,
                null,
                7,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                null,
                false,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null,
                null,
                null,
                null,
                List.of(),
                List.of(firstEventId, secondEventId),
                null,
                null);

        assertThat(toResponse(result).getCascadedEventIds()).containsExactly(firstEventId, secondEventId);
    }

    @Test
    void toResponse_aGameWithoutCascadesReportsAnEmptyCascadedEventList() {
        var response = toResponse(resultWithHand(Phase.ACTION_ROUND_2, 2, List.of()));

        assertThat(response.getChain()).isNull();
        assertThat(response.getCascadedEventIds()).isEmpty();
    }

    @Test
    void toResponse_mapsActiveEventOutcomesWithTheirPrintedStartingWeights() {
        var eventId = UUID.randomUUID();
        var outcomeIds = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_1,
                "PROPHETS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(new GameActiveEvent(
                        eventId,
                        0,
                        "The Plague Ship in Harbor",
                        CarryOverState.STALLED,
                        List.of(
                                new EventOutcome(outcomeIds.get(0), "Contained", 60),
                                new EventOutcome(outcomeIds.get(1), "Spreads", 25),
                                new EventOutcome(outcomeIds.get(2), "Sunk", 15)))),
                null,
                null,
                null);

        var response = toResponse(result);

        assertThat(response.getActiveEvents()).singleElement().satisfies(event -> {
            assertThat(event.getEventId()).isEqualTo(eventId);
            assertThat(event.getCarryOverState().getValue()).isEqualTo("STALLED");
            assertThat(event.getOutcomes())
                    .extracting(
                            io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.EventOutcome
                                    ::getOutcomeId,
                            io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.EventOutcome
                                    ::getInitialProbability)
                    .containsExactly(
                            tuple(outcomeIds.get(0), 60), tuple(outcomeIds.get(1), 25), tuple(outcomeIds.get(2), 15));
        });
    }

    @Test
    void toResponse_noChainMapsToNull() {
        var response = toResponse(resultWithHand(Phase.ACTION_ROUND_2, 2, List.of()));

        assertThat(response.getChain()).isNull();
    }

    @Test
    void toResponse_mapsRecoverableCoordinatesDeadlinesAndContext() {
        var paradoxId = UUID.randomUUID();
        var affectedEventId = UUID.randomUUID();
        var affectedOutcomeId = UUID.randomUUID();
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.PARADOX_RESOLUTION,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(),
                null,
                null,
                null,
                41,
                Instant.parse("2026-09-16T00:00:00Z"),
                3,
                null,
                null,
                Instant.parse("2026-09-16T00:05:00Z"),
                false,
                true,
                List.of(new DetectedParadox(
                        GAME_ID, 2, paradoxId, ParadoxType.DEAD_HEAT, affectedEventId, List.of(affectedOutcomeId))),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null,
                null);

        var response = toResponse(result);

        assertThat(response.getRevision()).isEqualTo(41);
        assertThat(response.getLastUpdatedAt()).isEqualTo(OffsetDateTime.parse("2026-09-16T00:00:00Z"));
        assertThat(response.getRoundNumber()).isEqualTo(3);
        assertThat(response.getDeadlines().getHandSelectionExpiresAt()).isNull();
        assertThat(response.getDeadlines().getActionRoundExpiresAt()).isNull();
        assertThat(response.getDeadlines().getParadoxResolutionExpiresAt())
                .isEqualTo(OffsetDateTime.parse("2026-09-16T00:05:00Z"));
        assertThat(response.getPhaseContext().getDeclarationOpen()).isFalse();
        assertThat(response.getPhaseContext().getParadoxOpen()).isTrue();
        assertThat(response.getPhaseContext().getParadoxes()).singleElement().satisfies(paradox -> {
            assertThat(paradox.getParadoxId()).isEqualTo(paradoxId);
            assertThat(paradox.getType())
                    .isEqualTo(
                            io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.ParadoxType
                                    .DEAD_HEAT);
            assertThat(paradox.getAffectedEventId()).isEqualTo(affectedEventId);
            assertThat(paradox.getAffectedOutcomeIds()).containsExactly(affectedOutcomeId);
        });
    }

    @Test
    void toResponse_mapsAnOpenDeclarationWindowWithTheCallersEligibleModes() {
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ERA_START,
                "ACTIVISTS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(),
                null,
                null,
                null,
                7,
                null,
                null,
                null,
                null,
                Instant.parse("2026-09-16T00:00:30Z"),
                null,
                true,
                List.of(DeclarationOffer.Mode.MOMENTUM, DeclarationOffer.Mode.RALLY),
                false,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                null,
                null);

        var response = toResponse(result);

        assertThat(response.getDeadlines().getDeclarationExpiresAt())
                .isEqualTo(OffsetDateTime.parse("2026-09-16T00:00:30Z"));
        assertThat(response.getPhaseContext().getDeclarationOpen()).isTrue();
        assertThat(response.getMyEligibleDeclarationModes())
                .containsExactly(ActivistDeclarationMode.MOMENTUM, ActivistDeclarationMode.RALLY);
    }

    @Test
    void toResponse_closedDeclarationWindowOmitsEligibleModes() {
        var response = toResponse(resultWithHand(Phase.ACTION_ROUND_1, 2, List.of()));

        assertThat(response.getMyEligibleDeclarationModes()).isNull();
    }

    @Test
    void toResponse_absentRecoverableListsMapToNull() {
        var response = toResponse(resultWithHand(Phase.ACTION_ROUND_2, 2, List.of()));

        assertThat(response.getPublicBands()).isNull();
        assertThat(response.getDeclarations()).isNull();
        assertThat(response.getExposeFacts()).isNull();
        assertThat(response.getMySubmissions()).isNull();
        assertThat(response.getResult()).isNull();
    }

    @Test
    void toResponse_mapsPublicBandsAndDeclarations() {
        var eventId = UUID.randomUUID();
        var outcomeId = UUID.randomUUID();
        var declarer = UUID.randomUUID();
        var targetEventId = UUID.randomUUID();
        var targetOutcomeId = UUID.randomUUID();
        var result = resultWithRecoverable(
                List.of(new PublicBand(
                        GAME_ID, 2, eventId, 2, List.of(new PublicBand.OutcomeBand(outcomeId, "MEDIUM")))),
                List.of(new PublicDeclaration(GAME_ID, 2, declarer, "MOMENTUM", targetEventId, targetOutcomeId)),
                List.of(),
                List.of());

        var response = toResponse(result);

        assertThat(response.getPublicBands()).singleElement().satisfies(band -> {
            assertThat(band.getEventId()).isEqualTo(eventId);
            assertThat(band.getObservedInRound()).isEqualTo(2);
            assertThat(band.getOutcomes()).singleElement().satisfies(outcome -> {
                assertThat(outcome.getOutcomeId()).isEqualTo(outcomeId);
                assertThat(outcome.getBand().getValue()).isEqualTo("MEDIUM");
            });
        });
        assertThat(response.getDeclarations()).singleElement().satisfies(declaration -> {
            assertThat(declaration.getPlayerId()).isEqualTo(declarer);
            assertThat(declaration.getMode().getValue()).isEqualTo("MOMENTUM");
            assertThat(declaration.getTargetEventId()).isEqualTo(targetEventId);
            assertThat(declaration.getTargetOutcomeId()).isEqualTo(targetOutcomeId);
            assertThat(declaration.getEraNumber()).isEqualTo(2);
        });
    }

    @Test
    void toResponse_mapsExposeFactsAndOwnSubmissionsWithoutBudgetsOrProgress() {
        var activist = UUID.randomUUID();
        var target = UUID.randomUUID();
        var targetEventId = UUID.randomUUID();
        var targetOutcomeId = UUID.randomUUID();
        var playerId = UUID.randomUUID();
        var result = resultWithRecoverable(
                List.of(),
                List.of(),
                List.of(new ExposeFact(
                        GAME_ID, 2, activist, target, 2, "SWING", targetEventId, null, targetOutcomeId, false)),
                List.of(new PlayerSubmission(
                        GAME_ID,
                        playerId,
                        2,
                        1,
                        PlayerSubmission.SubmissionWindow.ACTION,
                        PlayerSubmission.SubmissionChoice.CARD,
                        new PlayerSubmission.SubmittedCard(UUID.randomUUID(), "PUSH", "I", null),
                        null,
                        null)));

        var response = toResponse(result);

        assertThat(response.getExposeFacts()).singleElement().satisfies(fact -> {
            assertThat(fact.getActivistPlayerId()).isEqualTo(activist);
            assertThat(fact.getTargetPlayerId()).isEqualTo(target);
            assertThat(fact.getRoundNumber()).isEqualTo(2);
            assertThat(fact.getSignature().getType().getValue()).isEqualTo("SWING");
            assertThat(fact.getBehaviorChanged()).isFalse();
        });
        assertThat(response.getMySubmissions()).singleElement().satisfies(submission -> {
            assertThat(submission.getEraNumber()).isEqualTo(2);
            assertThat(submission.getRoundNumber()).isEqualTo(1);
            assertThat(submission.getWindow().getValue()).isEqualTo("ACTION");
            assertThat(submission.getStatus().getValue()).isEqualTo("ACCEPTED");
            assertThat(submission.getChoice().getValue()).isEqualTo("CARD");
        });
        assertThat(response.getMySpecialBudgets()).isEmpty();
        assertThat(response.getMyObjectiveProgress()).isNull();
    }

    private static GetPlayerGameStateUseCase.Result resultWithRecoverable(
            List<PublicBand> bands,
            List<PublicDeclaration> declarations,
            List<ExposeFact> exposeFacts,
            List<PlayerSubmission> submissions) {
        return new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_2,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(),
                null,
                null,
                null,
                7,
                null,
                2,
                null,
                null,
                null,
                false,
                false,
                List.of(),
                bands,
                declarations,
                exposeFacts,
                submissions,
                null,
                null);
    }

    @Test
    void toResponse_mapsAuthoritativeTerminalResult() {
        var winnerId = UUID.randomUUID();
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.GAME_ENDED,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                20,
                List.of(),
                List.of(),
                null,
                null,
                null,
                99,
                null,
                null,
                null,
                null,
                null,
                false,
                false,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                new TerminalResult(
                        GAME_ID,
                        "TIMELINE_COLLAPSED",
                        List.of(new TerminalResult.TerminalWinner(winnerId, "WEAVERS")),
                        List.of(new TerminalResult.TerminalScore(winnerId, "WEAVERS", 20))),
                null);

        var response = toResponse(result);

        assertThat(response.getResult()).satisfies(terminal -> {
            assertThat(terminal.getEndReason().getValue()).isEqualTo("TIMELINE_COLLAPSED");
            assertThat(terminal.getWinners()).singleElement().satisfies(winner -> {
                assertThat(winner.getPlayerId()).isEqualTo(winnerId);
                assertThat(winner.getFaction().name()).isEqualTo("WEAVERS");
                assertThat(winner.getWinType()).isNull();
                assertThat(winner.getWinConditions()).isNull();
            });
            assertThat(terminal.getFinalScores()).singleElement().satisfies(score -> {
                assertThat(score.getPlayerId()).isEqualTo(winnerId);
                assertThat(score.getScore()).isEqualTo(20);
            });
            assertThat(terminal.getRevealBoundary().getValue()).isEqualTo("FACTIONS_AND_SCORES_PUBLIC");
        });
    }

    @Test
    void toResponse_unmappableEndReasonOmitsResultRatherThanFabricatingOne() {
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.GAME_ENDED,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                20,
                List.of(),
                List.of(),
                null,
                null,
                null,
                99,
                null,
                null,
                null,
                null,
                null,
                false,
                false,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                new TerminalResult(GAME_ID, "FUTURE_END_REASON", List.of(), List.of()),
                null);

        var response = toResponse(result);

        assertThat(response.getResult()).isNull();
    }

    @Test
    void toResponse_allPlayersAbandoned_mapsNoWinnersEveryScoreAndRevealBoundary() {
        var firstPlayer = UUID.randomUUID();
        var secondPlayer = UUID.randomUUID();
        var response = toResponse(resultWithTerminal(new TerminalResult(
                GAME_ID,
                "ALL_PLAYERS_ABANDONED",
                List.of(),
                List.of(
                        new TerminalResult.TerminalScore(firstPlayer, "PROPHETS", 12),
                        new TerminalResult.TerminalScore(secondPlayer, "WEAVERS", 7)))));

        assertThat(response.getResult()).satisfies(terminal -> {
            assertThat(terminal.getEndReason()).isEqualTo(GameResult.EndReasonEnum.ALL_PLAYERS_ABANDONED);
            assertThat(terminal.getWinners()).isEmpty();
            assertThat(terminal.getFinalScores())
                    .extracting(FinalScore::getPlayerId, FinalScore::getScore)
                    .containsExactly(tuple(firstPlayer, 12), tuple(secondPlayer, 7));
            assertThat(terminal.getRevealBoundary())
                    .isEqualTo(GameResult.RevealBoundaryEnum.FACTIONS_AND_SCORES_PUBLIC);
        });
    }

    @Test
    void toResponse_winConditionMetWithMixedWinTypes_mapsEachWinnersWinType() {
        var scoreWinner = UUID.randomUUID();
        var objectiveWinner = UUID.randomUUID();
        var response = toResponse(resultWithTerminal(new TerminalResult(
                GAME_ID,
                "WIN_CONDITION_MET",
                List.of(
                        new TerminalResult.TerminalWinner(scoreWinner, "WEAVERS", "SCORE_THRESHOLD"),
                        new TerminalResult.TerminalWinner(objectiveWinner, "REVISIONISTS", "FACTION_OBJECTIVE")),
                List.of())));

        assertThat(response.getResult()).satisfies(terminal -> {
            assertThat(terminal.getEndReason()).isEqualTo(GameResult.EndReasonEnum.WIN_CONDITION_MET);
            assertThat(terminal.getWinners())
                    .extracting(GameWinner::getPlayerId, GameWinner::getWinType)
                    .containsExactly(
                            tuple(scoreWinner, GameWinner.WinTypeEnum.SCORE_THRESHOLD),
                            tuple(objectiveWinner, GameWinner.WinTypeEnum.FACTION_OBJECTIVE));
        });
    }

    @Test
    void toResponse_lastPlayerStanding_mapsTheWinnersWinType() {
        var winnerId = UUID.randomUUID();
        var response = toResponse(resultWithTerminal(new TerminalResult(
                GAME_ID,
                "WIN_CONDITION_MET",
                List.of(new TerminalResult.TerminalWinner(winnerId, "ERASERS", "LAST_PLAYER_STANDING")),
                List.of(new TerminalResult.TerminalScore(winnerId, "ERASERS", 7)))));

        assertThat(response.getResult().getWinners()).singleElement().satisfies(winner -> {
            assertThat(winner.getWinType()).isEqualTo(GameWinner.WinTypeEnum.LAST_PLAYER_STANDING);
            assertThat(winner.getWinConditions()).isNull();
        });
    }

    @Test
    void toResponse_doubleConditionWinner_servesBothConditionsInOrder() {
        var winnerId = UUID.randomUUID();
        var response = toResponse(resultWithTerminal(new TerminalResult(
                GAME_ID,
                "WIN_CONDITION_MET",
                List.of(new TerminalResult.TerminalWinner(
                        winnerId, "PROPHETS", "SCORE_THRESHOLD", List.of("SCORE_THRESHOLD", "FACTION_OBJECTIVE"))),
                List.of())));

        assertThat(response.getResult().getWinners()).singleElement().satisfies(winner -> {
            assertThat(winner.getWinType()).isEqualTo(GameWinner.WinTypeEnum.SCORE_THRESHOLD);
            assertThat(winner.getWinConditions())
                    .containsExactly(WinCondition.SCORE_THRESHOLD, WinCondition.FACTION_OBJECTIVE);
        });
    }

    @Test
    void toResponse_objectiveWinner_servesSingleCondition() {
        var winnerId = UUID.randomUUID();
        var response = toResponse(resultWithTerminal(new TerminalResult(
                GAME_ID,
                "WIN_CONDITION_MET",
                List.of(new TerminalResult.TerminalWinner(
                        winnerId, "ACTIVISTS", "FACTION_OBJECTIVE", List.of("FACTION_OBJECTIVE"))),
                List.of())));

        assertThat(response.getResult().getWinners()).singleElement().satisfies(winner -> {
            assertThat(winner.getWinType()).isEqualTo(GameWinner.WinTypeEnum.FACTION_OBJECTIVE);
            assertThat(winner.getWinConditions()).containsExactly(WinCondition.FACTION_OBJECTIVE);
        });
    }

    @Test
    void toResponse_stabilizedWinner_carriesNoConditions() {
        var winnerId = UUID.randomUUID();
        var response = toResponse(resultWithTerminal(new TerminalResult(
                GAME_ID,
                "TIMELINE_STABILIZED",
                List.of(new TerminalResult.TerminalWinner(winnerId, "WEAVERS")),
                List.of())));

        assertThat(response.getResult().getWinners()).singleElement().satisfies(winner -> {
            assertThat(winner.getWinType()).isNull();
            assertThat(winner.getWinConditions()).isNull();
        });
    }

    @Test
    void toResponse_abnormalEnding_mapsReasonWithoutWinners() {
        var playerId = UUID.randomUUID();
        var response = toResponse(resultWithTerminal(new TerminalResult(
                GAME_ID,
                "DECK_EXHAUSTED",
                List.of(),
                List.of(new TerminalResult.TerminalScore(playerId, "PROPHETS", 12)))));

        assertThat(response.getResult()).satisfies(terminal -> {
            assertThat(terminal.getEndReason()).isEqualTo(GameResult.EndReasonEnum.DECK_EXHAUSTED);
            assertThat(terminal.getWinners()).isEmpty();
            assertThat(terminal.getFinalScores())
                    .singleElement()
                    .extracting(FinalScore::getScore)
                    .isEqualTo(12);
        });
    }

    private static GetPlayerGameStateUseCase.Result resultWithTerminal(TerminalResult terminal) {
        return new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.GAME_ENDED,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                20,
                List.of(),
                List.of(),
                null,
                null,
                null,
                99,
                null,
                null,
                null,
                null,
                null,
                false,
                false,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                terminal,
                null);
    }

    @Test
    void toResponse_mapsTheCallersForesightPreviewInDeckOrder() {
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var outcome = UUID.randomUUID();

        var response = toResponse(resultWithForesight(new ForesightPreview(
                GAME_ID,
                UUID.randomUUID(),
                2,
                3,
                List.of(
                        new ForesightPreviewEvent(
                                first, "Collapse", List.of(new ForesightPreviewOutcome(outcome, "Falls", 60))),
                        new ForesightPreviewEvent(second, "Rise", List.of())),
                null)));

        assertThat(response.getMyForesightPreview()).satisfies(preview -> {
            assertThat(preview.getNextEraNumber()).isEqualTo(3);
            assertThat(preview.getEmptyReason()).isNull();
            assertThat(preview.getRevealedEvents())
                    .extracting(event -> event.getCatalogEventId())
                    .containsExactly(first, second);
            assertThat(preview.getRevealedEvents().getFirst().getTitle()).isEqualTo("Collapse");
            assertThat(preview.getRevealedEvents().getFirst().getOutcomes())
                    .singleElement()
                    .satisfies(mapped -> {
                        assertThat(mapped.getCatalogOutcomeId()).isEqualTo(outcome);
                        assertThat(mapped.getDescription()).isEqualTo("Falls");
                    });
        });
    }

    @Test
    void toResponse_mapsTheFinalEraEmptyPreviewWithItsReason() {
        var response = toResponse(
                resultWithForesight(new ForesightPreview(GAME_ID, UUID.randomUUID(), 3, 4, List.of(), "FINAL_ERA")));

        assertThat(response.getMyForesightPreview()).satisfies(preview -> {
            assertThat(preview.getRevealedEvents()).isEmpty();
            assertThat(preview.getEmptyReason()).isEqualTo("FINAL_ERA");
        });
    }

    @Test
    void toResponse_noForesightPreviewMapsToNull() {
        assertThat(toResponse(resultWithFaction("PROPHETS")).getMyForesightPreview())
                .isNull();
    }

    private static GetPlayerGameStateUseCase.Result resultWithForesight(ForesightPreview preview) {
        return new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_2,
                "PROPHETS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(),
                List.of(),
                null,
                null,
                null,
                1,
                null,
                2,
                null,
                null,
                null,
                false,
                false,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null,
                preview);
    }

    private static GetPlayerGameStateUseCase.Result resultWithFaction(String faction) {
        return new GetPlayerGameStateUseCase.Result(
                GAME_ID, 2, Phase.ACTION_ROUND_1, faction, List.of(), null, List.of(), 0, List.of(), List.of());
    }

    private static GetPlayerGameStateUseCase.Result resultWithHand(Phase phase, int eraNumber, List<HandCard> hand) {
        return new GetPlayerGameStateUseCase.Result(
                GAME_ID, eraNumber, phase, "ERASERS", hand, null, List.of(), 0, List.of(), List.of());
    }

    @Test
    void toResponse_mapsInfluenceIntelWithItsMimicInfluencers() {
        var cardInfluencer = UUID.randomUUID();
        var mimicInfluencer = UUID.randomUUID();
        var intel = new RevealedInfluenceIntel(
                GAME_ID,
                UUID.randomUUID(),
                2,
                UUID.randomUUID(),
                2,
                List.of(cardInfluencer, mimicInfluencer),
                List.of(mimicInfluencer));
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID, 2, Phase.ACTION_ROUND_2, "ERASERS", List.of(), null, List.of(intel), 0, List.of(), List.of());

        var response = toResponse(result);

        assertThat(response.getMyRevealedIntel()).singleElement().satisfies(revealed -> {
            assertThat(revealed.getInfluencerPlayerIds()).containsExactly(cardInfluencer, mimicInfluencer);
            assertThat(revealed.getMimicInfluencerPlayerIds()).containsExactly(mimicInfluencer);
        });
    }

    @Test
    void toResponse_mapsRosterFactionsToTheSharedEnum() {
        var revealed = UUID.randomUUID();
        var hidden = UUID.randomUUID();
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_1,
                "WEAVERS",
                List.of(),
                null,
                List.of(),
                0,
                List.of(
                        new GamePlayer(revealed, 4, true, "WEAVERS", "Ada"),
                        new GamePlayer(hidden, 3, true, null, "Bo")),
                List.of());

        var response = toResponse(result);

        assertThat(response.getMyFaction()).isEqualTo(Faction.WEAVERS);
        assertThat(response.getPlayers())
                .extracting(PlayerInGame::getPlayerId, PlayerInGame::getFaction)
                .containsExactly(tuple(revealed, Faction.WEAVERS), tuple(hidden, null));
    }

    @Test
    void toResponse_mapsPendingHandSelectionCardTypesToTheSharedEnum() {
        var cardInstanceId = UUID.randomUUID();
        var expiresAt = Instant.parse("2026-09-30T12:00:00Z");
        var result = new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.HAND_SELECTION,
                "ERASERS",
                List.of(),
                new PendingHandSelection(List.of(new PendingHandCard(cardInstanceId, "TRACE", "II", 3)), expiresAt),
                List.of(),
                0,
                List.of(),
                List.of());

        var response = toResponse(result);

        assertThat(response.getPendingHandSelection().getCards())
                .singleElement()
                .satisfies(card -> {
                    assertThat(card.getCardInstanceId()).isEqualTo(cardInstanceId);
                    assertThat(card.getCardType()).isEqualTo(CardType.TRACE);
                    assertThat(card.getGrade()).isEqualTo(CardGrade.II);
                    assertThat(card.getDealSlot()).isEqualTo(3);
                });
    }

    @Test
    void toResponse_mapsGameHistoryHandCardTypesToTheSharedEnum() {
        var cardInstanceId = UUID.randomUUID();
        var result = new GetGameHistoryUseCase.Result(
                GAME_ID,
                List.of(new GetGameHistoryUseCase.EraResult(
                        1, List.of(), 0, List.of(), List.of(new DealtCard(cardInstanceId, "NULLIFY", "III", 5)))));

        var response = ProjectionRestMapper.toResponse(result);

        assertThat(response.getEras())
                .singleElement()
                .satisfies(era -> assertThat(era.getMyHand()).singleElement().satisfies(card -> {
                    assertThat(card.getCardInstanceId()).isEqualTo(cardInstanceId);
                    assertThat(card.getCardType()).isEqualTo(CardType.NULLIFY);
                    assertThat(card.getGrade()).isEqualTo(CardGrade.III);
                    assertThat(card.getDealSlot()).isEqualTo(5);
                }));
    }

    @Test
    void toResponse_eraPlacementServesTheVictoryRulesAndEverySeatsMatchPoints() {
        var scored = UUID.randomUUID();
        var fresh = UUID.randomUUID();
        var rules = new io.github.temporalrift.read.projection.domain.model.VictoryRules(
                GAME_ID,
                io.github.temporalrift.read.projection.domain.model.VictoryRules.StandingsFormat.ERA_PLACEMENT,
                List.of(3, 2, 1),
                false,
                null);
        var players = List.of(
                new GamePlayer(scored, 9, true, null, "Ada")
                        .withMatchPoints(1, new io.github.temporalrift.read.projection.domain.model.MatchPoints(5, 2)),
                new GamePlayer(fresh, 4, true, null, "Bo"));

        var response = toResponse(
                resultWithStandings(players.stream().map(rules::publicView).toList(), List.of(), rules));

        assertThat(response.getVictory().getStandingsFormat().getValue()).isEqualTo("ERA_PLACEMENT");
        assertThat(response.getVictory().getPlacementAwards()).containsExactly(3, 2, 1);
        assertThat(response.getVictory().getNormalVictory()).isFalse();
        assertThat(response.getVictory().getWinScoreThreshold()).isNull();
        assertThat(response.getPlayers())
                .extracting(
                        PlayerInGame::getPlayerId,
                        player -> player.getMatchPoints().getNumerator(),
                        player -> player.getMatchPoints().getDenominator())
                .containsExactly(tuple(scored, 5, 2), tuple(fresh, 0, 1));
    }

    @Test
    void toResponse_totalRaceOmitsPlacementAwardsAndMatchPoints() {
        var rules = new io.github.temporalrift.read.projection.domain.model.VictoryRules(
                GAME_ID,
                io.github.temporalrift.read.projection.domain.model.VictoryRules.StandingsFormat.TOTAL,
                null,
                true,
                30);
        var players = List.of(rules.publicView(new GamePlayer(UUID.randomUUID(), 9, true, null, "Ada")));

        var response = toResponse(resultWithStandings(players, List.of(), rules));

        assertThat(response.getVictory().getStandingsFormat().getValue()).isEqualTo("TOTAL");
        assertThat(response.getVictory().getPlacementAwards()).isNull();
        assertThat(response.getVictory().getWinScoreThreshold()).isEqualTo(30);
        assertThat(response.getPlayers())
                .singleElement()
                .satisfies(player -> assertThat(player.getMatchPoints()).isNull());
    }

    @Test
    void toResponse_withoutVictoryRulesOmitsThem() {
        var response = toResponse(resultWithStandings(List.of(), List.of(), null));

        assertThat(response.getVictory()).isNull();
    }

    @Test
    void toResponse_mapsTheBlockedAnnihilateEffectOnlyWhereSet() {
        var annihilate = new PlayerSubmission(
                GAME_ID,
                UUID.randomUUID(),
                2,
                1,
                PlayerSubmission.SubmissionWindow.ACTION,
                PlayerSubmission.SubmissionChoice.SPECIAL,
                null,
                "ANNIHILATE",
                null);
        var submissions =
                List.of(annihilate.withEffect(PlayerSubmission.Effect.BLOCKED_BY_CHAIN_PROTECTION), annihilate);

        var response = toResponse(resultWithStandings(List.of(), submissions, null));

        assertThat(response.getMySubmissions())
                .extracting(submission -> submission.getEffect() == null
                        ? null
                        : submission.getEffect().getValue())
                .containsExactly("BLOCKED_BY_CHAIN_PROTECTION", null);
    }

    @Test
    void toResponse_copiesFinalMatchPointsOnlyWhenPresent() {
        var placed = UUID.randomUUID();
        var unplaced = UUID.randomUUID();
        var response = toResponse(resultWithTerminal(new TerminalResult(
                GAME_ID,
                "TIMELINE_COLLAPSED",
                List.of(),
                List.of(
                        new TerminalResult.TerminalScore(
                                placed,
                                "WEAVERS",
                                12,
                                new io.github.temporalrift.read.projection.domain.model.MatchPoints(7, 3)),
                        new TerminalResult.TerminalScore(unplaced, "ERASERS", 9)))));

        assertThat(response.getResult().getFinalScores())
                .extracting(score -> score.getMatchPoints() == null
                        ? null
                        : score.getMatchPoints().getNumerator() + "/"
                                + score.getMatchPoints().getDenominator())
                .containsExactly("7/3", null);
    }

    @Test
    void toResponse_mapsHistoryStandingsAndOmitsThemWhenAbsent() {
        var playerId = UUID.randomUUID();
        var result = new GetGameHistoryUseCase.Result(
                GAME_ID,
                List.of(
                        new GetGameHistoryUseCase.EraResult(
                                1,
                                List.of(),
                                0,
                                List.of(),
                                List.of(),
                                List.of(new io.github.temporalrift.read.projection.domain.model.EraStanding(
                                        playerId,
                                        14,
                                        new io.github.temporalrift.read.projection.domain.model.MatchPoints(3, 1)))),
                        new GetGameHistoryUseCase.EraResult(2, List.of(), 0, List.of(), List.of())));

        var response = ProjectionRestMapper.toResponse(result);

        assertThat(response.getEras().getFirst().getStandings()).singleElement().satisfies(standing -> {
            assertThat(standing.getPlayerId()).isEqualTo(playerId);
            assertThat(standing.getEraScore()).isEqualTo(14);
            assertThat(standing.getEraAward().getNumerator()).isEqualTo(3);
            assertThat(standing.getEraAward().getDenominator()).isEqualTo(1);
        });
        assertThat(response.getEras().get(1).getStandings()).isNull();
    }

    private static GetPlayerGameStateUseCase.Result resultWithStandings(
            List<GamePlayer> players,
            List<PlayerSubmission> submissions,
            io.github.temporalrift.read.projection.domain.model.VictoryRules victory) {
        return new GetPlayerGameStateUseCase.Result(
                GAME_ID,
                2,
                Phase.ACTION_ROUND_2,
                "ERASERS",
                List.of(),
                null,
                List.of(),
                0,
                players,
                List.of(),
                null,
                null,
                null,
                1,
                null,
                2,
                null,
                null,
                null,
                null,
                false,
                null,
                false,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                submissions,
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                null,
                null,
                victory,
                null,
                null,
                null,
                null);
    }
}
