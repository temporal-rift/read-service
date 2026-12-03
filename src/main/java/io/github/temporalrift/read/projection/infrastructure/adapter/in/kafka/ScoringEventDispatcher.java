package io.github.temporalrift.read.projection.infrastructure.adapter.in.kafka;

import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.Consumer;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.EraStandingsUpdatedPayload;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.EventHeaders;
import io.github.temporalrift.asyncapi.scoringevents.GeneratedChannelContract.ScoresUpdatedPayload;

/**
 * The {@code scoring-event} slice of {@code game.events}; {@link ProjectionEventApplier} projects both of its message
 * types.
 */
class ScoringEventDispatcher implements Consumer {

    private final ProjectionEventApplier applier;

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
