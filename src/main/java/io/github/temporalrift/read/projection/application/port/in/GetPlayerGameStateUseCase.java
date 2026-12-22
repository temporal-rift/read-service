package io.github.temporalrift.read.projection.application.port.in;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.github.temporalrift.read.projection.domain.model.DeclarationOffer;
import io.github.temporalrift.read.projection.domain.model.DetectedParadox;
import io.github.temporalrift.read.projection.domain.model.ExposeFact;
import io.github.temporalrift.read.projection.domain.model.ForesightPreview;
import io.github.temporalrift.read.projection.domain.model.GameActiveEvent;
import io.github.temporalrift.read.projection.domain.model.GameChain;
import io.github.temporalrift.read.projection.domain.model.GamePlayer;
import io.github.temporalrift.read.projection.domain.model.HandCard;
import io.github.temporalrift.read.projection.domain.model.LastRoundSummary;
import io.github.temporalrift.read.projection.domain.model.ObjectiveBoard;
import io.github.temporalrift.read.projection.domain.model.PendingHandSelection;
import io.github.temporalrift.read.projection.domain.model.Phase;
import io.github.temporalrift.read.projection.domain.model.PlayerSubmission;
import io.github.temporalrift.read.projection.domain.model.PublicBand;
import io.github.temporalrift.read.projection.domain.model.PublicDeclaration;
import io.github.temporalrift.read.projection.domain.model.ResolutionCardOffer;
import io.github.temporalrift.read.projection.domain.model.RevealedIntelEntry;
import io.github.temporalrift.read.projection.domain.model.RoundActionMode;
import io.github.temporalrift.read.projection.domain.model.RoundPlan;
import io.github.temporalrift.read.projection.domain.model.SpecialAvailability;
import io.github.temporalrift.read.projection.domain.model.TerminalResult;
import io.github.temporalrift.read.projection.domain.model.VictoryRules;

public interface GetPlayerGameStateUseCase {

    /** @throws io.github.temporalrift.read.projection.domain.model.PlayerNotInGameException if not a participant */
    Result get(UUID gameId, UUID playerId);

    /**
     * The participant's entitled view. {@code mySpecialBudgets} and {@code myObjectiveProgress} stay
     * absent: no consumed owner fact carries budgets or progress counts, and deriving them would
     * implement write-side game rules. The websocket SNAPSHOT serializes this same record, so REST
     * and notification snapshots share safe semantics by construction.
     */
    record Result(
            UUID gameId,
            int eraNumber,
            Phase phase,
            String myFaction,
            List<HandCard> myHand,
            PendingHandSelection pendingHandSelection,
            List<RevealedIntelEntry> myRevealedIntel,
            int myScore,
            List<GamePlayer> players,
            List<GameActiveEvent> activeEvents,
            LastRoundSummary lastRoundSummary,
            Integer myJammedUntilRound,
            GameChain chain,
            long revision,
            Instant lastUpdatedAt,
            Integer roundNumber,
            Instant handSelectionExpiresAt,
            Instant actionRoundExpiresAt,
            Instant declarationExpiresAt,
            Instant paradoxResolutionExpiresAt,
            boolean declarationOpen,
            List<DeclarationOffer.Mode> myEligibleDeclarationModes,
            boolean paradoxOpen,
            List<DetectedParadox> openParadoxes,
            List<PublicBand> publicBands,
            List<PublicDeclaration> declarations,
            List<ExposeFact> exposeFacts,
            List<PlayerSubmission> mySubmissions,
            TerminalResult terminalResult,
            ForesightPreview myForesightPreview,
            SubmissionProgress actionRoundProgress,
            SubmissionProgress paradoxResolutionProgress,
            List<UUID> affectedEventIds,
            List<UUID> cascadedEventIds,
            List<ResolutionCardOffer.Card> myEligibleResolutionCards,
            List<SpecialAvailability> mySpecialAvailability,
            VictoryRules victory,
            RoundActionMode actionMode,
            RoundPlan.View myRoundPlan,
            List<UUID> readyPlayerIds,
            ObjectiveBoard.View objectives) {

        public record SubmissionProgress(int submittedCount, int totalPlayers, List<UUID> pendingPlayerIds) {
            public SubmissionProgress {
                pendingPlayerIds = List.copyOf(pendingPlayerIds);
            }
        }

        /** A result without victory rules: the field is absent ({@code null}). */
        public Result(
                UUID gameId,
                int eraNumber,
                Phase phase,
                String myFaction,
                List<HandCard> myHand,
                PendingHandSelection pendingHandSelection,
                List<RevealedIntelEntry> myRevealedIntel,
                int myScore,
                List<GamePlayer> players,
                List<GameActiveEvent> activeEvents,
                LastRoundSummary lastRoundSummary,
                Integer myJammedUntilRound,
                GameChain chain,
                long revision,
                Instant lastUpdatedAt,
                Integer roundNumber,
                Instant handSelectionExpiresAt,
                Instant actionRoundExpiresAt,
                Instant declarationExpiresAt,
                Instant paradoxResolutionExpiresAt,
                boolean declarationOpen,
                List<DeclarationOffer.Mode> myEligibleDeclarationModes,
                boolean paradoxOpen,
                List<DetectedParadox> openParadoxes,
                List<PublicBand> publicBands,
                List<PublicDeclaration> declarations,
                List<ExposeFact> exposeFacts,
                List<PlayerSubmission> mySubmissions,
                TerminalResult terminalResult,
                ForesightPreview myForesightPreview,
                SubmissionProgress actionRoundProgress,
                SubmissionProgress paradoxResolutionProgress,
                List<UUID> affectedEventIds,
                List<UUID> cascadedEventIds,
                List<ResolutionCardOffer.Card> myEligibleResolutionCards,
                List<SpecialAvailability> mySpecialAvailability) {
            this(
                    gameId,
                    eraNumber,
                    phase,
                    myFaction,
                    myHand,
                    pendingHandSelection,
                    myRevealedIntel,
                    myScore,
                    players,
                    activeEvents,
                    lastRoundSummary,
                    myJammedUntilRound,
                    chain,
                    revision,
                    lastUpdatedAt,
                    roundNumber,
                    handSelectionExpiresAt,
                    actionRoundExpiresAt,
                    declarationExpiresAt,
                    paradoxResolutionExpiresAt,
                    declarationOpen,
                    myEligibleDeclarationModes,
                    paradoxOpen,
                    openParadoxes,
                    publicBands,
                    declarations,
                    exposeFacts,
                    mySubmissions,
                    terminalResult,
                    myForesightPreview,
                    actionRoundProgress,
                    paradoxResolutionProgress,
                    affectedEventIds,
                    cascadedEventIds,
                    myEligibleResolutionCards,
                    mySpecialAvailability,
                    null,
                    null,
                    null,
                    null,
                    null);
        }

        /** A result without special availability: the field is absent ({@code null}), not empty. */
        public Result(
                UUID gameId,
                int eraNumber,
                Phase phase,
                String myFaction,
                List<HandCard> myHand,
                PendingHandSelection pendingHandSelection,
                List<RevealedIntelEntry> myRevealedIntel,
                int myScore,
                List<GamePlayer> players,
                List<GameActiveEvent> activeEvents,
                LastRoundSummary lastRoundSummary,
                Integer myJammedUntilRound,
                GameChain chain,
                long revision,
                Instant lastUpdatedAt,
                Integer roundNumber,
                Instant handSelectionExpiresAt,
                Instant actionRoundExpiresAt,
                Instant declarationExpiresAt,
                Instant paradoxResolutionExpiresAt,
                boolean declarationOpen,
                List<DeclarationOffer.Mode> myEligibleDeclarationModes,
                boolean paradoxOpen,
                List<DetectedParadox> openParadoxes,
                List<PublicBand> publicBands,
                List<PublicDeclaration> declarations,
                List<ExposeFact> exposeFacts,
                List<PlayerSubmission> mySubmissions,
                TerminalResult terminalResult,
                ForesightPreview myForesightPreview,
                SubmissionProgress actionRoundProgress,
                SubmissionProgress paradoxResolutionProgress,
                List<UUID> affectedEventIds,
                List<UUID> cascadedEventIds,
                List<ResolutionCardOffer.Card> myEligibleResolutionCards) {
            this(
                    gameId,
                    eraNumber,
                    phase,
                    myFaction,
                    myHand,
                    pendingHandSelection,
                    myRevealedIntel,
                    myScore,
                    players,
                    activeEvents,
                    lastRoundSummary,
                    myJammedUntilRound,
                    chain,
                    revision,
                    lastUpdatedAt,
                    roundNumber,
                    handSelectionExpiresAt,
                    actionRoundExpiresAt,
                    declarationExpiresAt,
                    paradoxResolutionExpiresAt,
                    declarationOpen,
                    myEligibleDeclarationModes,
                    paradoxOpen,
                    openParadoxes,
                    publicBands,
                    declarations,
                    exposeFacts,
                    mySubmissions,
                    terminalResult,
                    myForesightPreview,
                    actionRoundProgress,
                    paradoxResolutionProgress,
                    affectedEventIds,
                    cascadedEventIds,
                    myEligibleResolutionCards,
                    null);
        }

        public Result(
                UUID gameId,
                int eraNumber,
                Phase phase,
                String myFaction,
                List<HandCard> myHand,
                PendingHandSelection pendingHandSelection,
                List<RevealedIntelEntry> myRevealedIntel,
                int myScore,
                List<GamePlayer> players,
                List<GameActiveEvent> activeEvents,
                LastRoundSummary lastRoundSummary,
                Integer myJammedUntilRound,
                GameChain chain,
                long revision,
                Instant lastUpdatedAt,
                Integer roundNumber,
                Instant handSelectionExpiresAt,
                Instant actionRoundExpiresAt,
                Instant paradoxResolutionExpiresAt,
                boolean declarationOpen,
                boolean paradoxOpen,
                List<DetectedParadox> openParadoxes,
                List<PublicBand> publicBands,
                List<PublicDeclaration> declarations,
                List<ExposeFact> exposeFacts,
                List<PlayerSubmission> mySubmissions,
                TerminalResult terminalResult,
                ForesightPreview myForesightPreview) {
            this(
                    gameId,
                    eraNumber,
                    phase,
                    myFaction,
                    myHand,
                    pendingHandSelection,
                    myRevealedIntel,
                    myScore,
                    players,
                    activeEvents,
                    lastRoundSummary,
                    myJammedUntilRound,
                    chain,
                    revision,
                    lastUpdatedAt,
                    roundNumber,
                    handSelectionExpiresAt,
                    actionRoundExpiresAt,
                    null,
                    paradoxResolutionExpiresAt,
                    declarationOpen,
                    null,
                    paradoxOpen,
                    openParadoxes,
                    publicBands,
                    declarations,
                    exposeFacts,
                    mySubmissions,
                    terminalResult,
                    myForesightPreview,
                    null,
                    null,
                    List.of(),
                    List.of(),
                    null);
        }

        public Result(
                UUID gameId,
                int eraNumber,
                Phase phase,
                String myFaction,
                List<HandCard> myHand,
                PendingHandSelection pendingHandSelection,
                List<RevealedIntelEntry> myRevealedIntel,
                int myScore,
                List<GamePlayer> players,
                List<GameActiveEvent> activeEvents) {
            this(
                    gameId,
                    eraNumber,
                    phase,
                    myFaction,
                    myHand,
                    pendingHandSelection,
                    myRevealedIntel,
                    myScore,
                    players,
                    activeEvents,
                    null,
                    null,
                    null);
        }

        public Result(
                UUID gameId,
                int eraNumber,
                Phase phase,
                String myFaction,
                List<HandCard> myHand,
                PendingHandSelection pendingHandSelection,
                List<RevealedIntelEntry> myRevealedIntel,
                int myScore,
                List<GamePlayer> players,
                List<GameActiveEvent> activeEvents,
                LastRoundSummary lastRoundSummary,
                Integer myJammedUntilRound,
                GameChain chain) {
            this(
                    gameId,
                    eraNumber,
                    phase,
                    myFaction,
                    myHand,
                    pendingHandSelection,
                    myRevealedIntel,
                    myScore,
                    players,
                    activeEvents,
                    lastRoundSummary,
                    myJammedUntilRound,
                    chain,
                    0,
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
                    List.of(),
                    null);
        }
    }
}
