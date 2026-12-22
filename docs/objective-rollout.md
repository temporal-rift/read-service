# Enabling objective games

Keep objective game creation disabled until every read-service instance uses the objective projection.
Stop earlier consumers before starting the new group members. Check that the projection schema includes
the objective board and campaign weights and that the game, timeline and actor-plan consumers have caught up.
Verify an opening and both participant views before enabling objective games.

While objective games are active, keep a compatible reader running. If a rollback is necessary, pause
objective traffic first. An older reader can acknowledge events without saving the objective fields.

If an older reader has consumed objective events, keep traffic paused. Verify that complete game,
timeline and actor-plan records are retained before rebuilding in a fresh schema with fresh consumer
positions and an empty processed-event ledger. Replaying into the old ledger can skip already claimed events.
Preserve the original projection until the rebuilt state, private views and banked history have been checked.
If records are missing, recover the source history before resuming traffic.

Preserve game-keyed timeline order and the original event IDs on retries. Weaver snapshots share a
partition. The reader freezes the opening match set and accepts subsequent movement in partition order.
Republishing an older snapshot as a new event would make it indistinguishable from a new move.
