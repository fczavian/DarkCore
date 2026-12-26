# Survival protection staging build

This is a candidate for testing on a copy of the server. Do not deploy over the only copy of a world. Back up the world, economy, inventories and plugin data together. Use Java 25 and the compatible server and plugin versions. Install a single DarkCore JAR on a stopped server. Keep combat logging disabled and check for independent PvP plugins.

## Before starting

- GriefPrevention is required by default for the new checks, including existing configs. Without it protected actions can be blocked server-wide. Set `access.require-griefprevention: false` in `plugins/DarkCore/protection/config.yml` only on intentionally GP-free servers. Set `access.require-worldguard: true` when relying on WG. Both integrations are separate server plugins. A detected but disabled provider blocks checks. Restart after changing plugins.
- Physical storage and cross-boundary automation guards default on. Check public service blocks, public farms, chest shops, hopper chains, doors and mounts with representative accounts. GP claims exclude automatic farm growth and random destinations. Same-region automation still needs native plugin rules.
- Spawners use the current GP claim owner or players with effective build trust, and allow everyone in wilderness, including worlds where GP claims are disabled. Missing GP blocks spawner use even if optional elsewhere. Access and container trust alone do not qualify. The original placer has no exception. Public or group build grants and GP build bypasses apply. Abandoning land exposes stock and XP immediately. Empty storage before abandoning a claim. Legacy tiles bind on first authorized use. Invalid records remain locked. Merge updated menu labels and test claim changes during open sessions.
- A pending-transfer field in database/spawners/data.yml locks ambiguous transfers. Stop the server, back up, match the recorded ID, action and actor with the inventory, XP and Vault ledger. Reconcile the stock and payout exactly once before clearing that field offline. Never automatically replay an unknown payout.
- Run the 47 cases in [the acceptance plan](survival-protection-plan.md). Treat its original findings as the pre-change baseline. Begin with S01 through S08, F01 through F09, V01, V04 and I13. Repeat after restart and with each provider unavailable. Only proceed with a live rollout after resolving denied-action side effects and outstanding balances.

## Verification limits

Compiled changed code with the Leaf 1.21.11 API and temporary GP and WG API signatures. Unchanged provider-specific classes were reused from the prior build. The temporary signatures are excluded from the JAR. The offline policy assertions in tools/ProtectionChecks.java cover ownership, invalid targets and record state only. No live cases have passed yet.

### Current staging changes

- **Spawners and crates.** A pending spawner break is saved before removal. The player, tile, tool, capacity, mode and claim are checked again before delivery. Transfers check the claim ID and owner. A matching tile can recover a pending placement on use. Orphaned marked tiles stay locked. Physical reward selection rechecks the crate location, distance, claim and current access. The permission-and-action editor is deferred.
- **Storage and farms.** Blast and fire guards cover registered spawners and claimed storage. Single-ended automation with an unknown physical endpoint is blocked when automation protection is enabled. This can affect virtual storage bridges. Placing a block, fluid flow, chunk unload or a module stop invalidates pending AutoFarm regrowth. A changed support block prevents replacement.
- **Trading.** Shop purchases check room first. Rejected deposits return sale items. Auction purchases save the sold flag, seller payment and buyer item claim in one SQLite transaction. The buyer receives the item through that claim. Uncertain payouts stay locked. Existing auction databases need the payout_state, payout_token and payout_updated_at columns. Back up before testing.
- **Movement and cleanup.** Home, Essentials and RTP callers check loaded terrain, footing, hazards and entry. Some marginal landing spots such as ledges can be rejected. Failed paired RTP can return a disconnected first player on rejoin during the same server session. Jailed players cannot open or manipulate menus. Gem use checks interaction permission. ClearLag skips metadata-bearing drops, shulkers and non-aging items.
- **Schematic pastes.** The preflight rejects claim columns and overlapping WorldGuard region bounding boxes, excluding the global region. Irregular regions can cause conservative rejections. Keep claim edits paused during a paste. Back up the world first.

### Recovery and outstanding tests

Do not replay an interrupted payment. Stop the server and back up player data, worlds, DarkCore and the economy together. Inspect the spawner pending-transfer record or query the auction database with `SELECT id,owner_uuid,type,amount,payout_token FROM auction_claims WHERE payout_state='PAYING';`. Match the token to the player inventory and payment ledger. Resolve only confirmed outcomes. A missing or ambiguous record needs manual review.

Offline checks passed for 18 policy and record assertions, 5 crate weights, 8 chest directions, 9 travel and paste cases and 8 SQLite purchase cases. These 48 checks are separate from the multiplayer acceptance cases. No live server cases have been run.

Remaining risks include external plugins that bypass Bukkit events, competing late cancellations, provider changes during Vault calls, interrupted writes across the economy and world saves, RTP returns across restarts, unloaded worlds, automation that bypasses crop events, Folia region boundaries and sustained load. Test the real plugin stack with ordinary accounts before rollout.

### SQLite recovery and contention

AuctionRecoveryChecks ran against the packaged purchase method using a temporary file-backed SQLite WAL database. A child JVM halted before commit and after commit. Reopening verified database integrity, rollback before commit and exactly one pair of claims after commit. A replay was rejected. In 20 rounds with 16 concurrent buyers per round, each listing sold once with one buyer item claim and one seller payment claim. These checks exclude Vault, the server scheduler, live inventories and the production writer queue.
