package io.github.temporalrift.read.projection.infrastructure.adapter.in.kafka;

import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.Consumer;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.EventHeaders;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.ObjectiveMarksBankedPayload;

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
}
