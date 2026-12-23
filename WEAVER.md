# Weaver projection compatibility

Deploy revision-aware readers before enabling revisioned writers. For each game, the first complete chain snapshot ends legacy delta handling across chain replacements. For each game and era, the first connection revision ends offset-based ordering. Keep both watermarks across restart. A hidden clear advances the connection watermark without making an owner visible.

A revisioned Thread or re-anchor from an earlier era can restore confirmed history and advance the chain revision. Its pending target has already expired. A legacy Thread from an earlier era cannot establish history and is ignored. Game end takes precedence over all snapshots.

Keep compatible consumers during rollback. If an old writer rewrote a projection or a historical snapshot was discarded, reconcile from authoritative records with fresh processing claims before resuming the game. Normal redelivery skips claimed records.
