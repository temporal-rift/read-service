package io.github.temporalrift.read.projection.infrastructure.adapter.in.kafka;

import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.Consumer;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.EraStandingsUpdatedPayload;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.EventHeaders;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.ObjectiveMarksBankedPayload;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.ScoresUpdatedPayload;

/**
 * Dispatches score, placement and objective snapshots from {@code game.events}.
 */
class ScoringEventDispatcher implements Consumer {

    private final ProjectionEventApplier applier;

    @Override
    public void onObjectiveMarksBanked(ObjectiveMarksBankedPayload payload, EventHeaders headers) {
        applier.applyObjectiveMarksBanked(payload);
    }

    ScoringEventDispatcher(ProjectionEventApplier applier) {
        this.applier = applier;
    }

    @Override
    public void onScoresUpdated(ScoresUpdatedPayload payload, EventHeaders headers) {
        applier.applyScoresUpdated(payload);
    }

    @Override
    public void onEraStandingsUpdated(EraStandingsUpdatedPayload payload, EventHeaders headers) {
        applier.applyEraStandingsUpdated(payload);
    }
}
