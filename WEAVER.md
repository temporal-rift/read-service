# Weaver projection compatibility

Deploy revision-aware readers before enabling revisioned writers. For each game, the first complete chain snapshot ends legacy delta handling across chain replacements. For each game and era, the first connection revision ends offset-based ordering. Keep both watermarks across restart. A hidden clear advances the connection watermark without making an owner visible.

A revisioned Thread or re-anchor from an earlier era can restore confirmed history and advance the chain revision. Its pending target has already expired. A legacy Thread from an earlier era cannot establish history and is ignored. Game end takes precedence over all snapshots.

Both legacy and revisioned Thread and re-anchor events bind the target to the event's era. Show it only during that open era. When the era is unknown, keep the confirmed history visible and hide the target until an authoritative update establishes its era.

## Upgrade and rollback

Before deploying, verify that the chain projection has a nullable integer `pending_era_number` and that Liquibase validates the baseline. For an existing database, align the schema and reconcile the affected changeset checksum before starting consumers. Do not infer the target era from the current game era.

Stop and drain all older projection writers before enabling era-aware writers. A reader that understands revisions alone can replace the target IDs while leaving the previous era in the row. During rollback, keep writers that update the target IDs and era together or pause consumption.

If older writers ran against the upgraded schema, suspend affected reads and writes. Rebuild the affected chains from authoritative records with isolated processing claims. Check the chain ID, revision, target IDs and era together before resuming. Normal redelivery skips claimed records.
