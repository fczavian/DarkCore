# DarkCore survival protection plan

> **Update:** A first implementation is available for staging. See [build status and migration instructions](staging.md). Findings below describe the original baseline.

**Release decision:** Test the combat change on staging. Keep private custom storage and overlapping public farms isolated until the access checks below pass. A successful JAR build says nothing about which actions a live claims plugin will cancel.

**Scope:** DarkCore 1.0.0, based on source revision `7adba40`. The combat change is implemented. The protection work below is a proposed engineering and acceptance plan. The server's plugin list, effective permissions, existing configurations, worlds and claims were unavailable. A source finding identifies a path that needs protection. It does not prove that an outsider succeeded on a particular server.

## 1. Immediate actions for the operator

1. **Preserve evidence first.** Save a consistent snapshot of the world, player inventories, GriefPrevention data, WorldGuard regions, permissions, DarkCore storage and economy data. Record the affected world and coordinates privately, item type, interaction, actor and owner UUIDs, timestamps, and changes to stock, XP or balances. Avoid a blanket world rollback that leaves payouts intact.
2. **Contain active theft.** If loss is ongoing, restrict logins to staff while testing on a copy. Temporarily deny `darkcore.spawner.use` and `darkcore.spawner.place` for affected player groups, review inherited wildcard and bypass permissions, and end outstanding menu sessions. This also restricts legitimate owners. Denying use alone leaves same-mob stacking and already-open menus unaddressed. Keep access restricted until there is a tested block on those paths. Do not delete placed spawners or their data.
3. **Separate conflicting features.** Set `enabled: false` in `plugins/DarkCore/autofarm/config.yml` where farm regions overlap private claims. Stop issuing drills and restrict existing drill use in affected worlds with a tested server rule. The drill admin permission only controls management. Isolate public crates and the RTP arena from private land. Until destinations are checked, restrict both queue commands and the automatic zone (`zone.enabled: false` in `rtp/rtp-queue.yml`).
4. **Protect transports and drops.** In `clearlag/config.yml`, set `remove.boats`, `remove.minecarts` and `remove.tridents` to false. Exclude affected survival worlds via `worlds-blacklist` if valuable ground items are disappearing. Check for a second cleanup plugin.
5. **Verify actual configuration.** Read the installed files under `plugins/DarkCore/`. Bundled defaults do not replace existing server files. Use a full stop and start after changing binaries. Avoid Bukkit hot reloads. Reproduce with ordinary non-OP accounts, never with the owner's admin account alone.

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

### Combat changes in this build

- DarkCore no longer registers its combat module or declares `/combat`. It starts no combat tag countdown, kick or logout punishment, command or item lock, pearl timer, safe-zone barrier, pushback or combat teleport lock. The old combat configuration can stay on disk. Reloading modules cannot register it.
- RTP no longer installs its separate damage-to-tag listener. Its normal movement and damage interruption during an **already pending** teleport and its regular cooldown remain. PvP, death messages, kill tracking, the queue and gems remain separate. The stock killstreak configuration still resets streaks on quit.
- Players can leave fights or attempt to teleport away. Enforce actual spawn PvP rules through the server's protection system. Check any independent combat plugin and GriefPrevention's own PvP and logout settings. This JAR does not change those.
- **Deployment:** Stop the staging server, keep a copy of the old JAR outside the plugins directory, install one copy of `build/DarkCore.jar`, then start with a compatible Java 25 server and dependencies. Check startup for linkage failures, duplicate plugins, command conflicts and region-thread exceptions. Verify C01–C04 below. No live server was changed.

## 2. Diagnose the reported access

Use a fresh private claim owned by A. Give B no trust, OP, team, global build permission or bypass. Use harmless marked test items. Log the permission decision and the actual result separately. Make one change between runs.

| Observation | First check | Next action |
|---|---|---|
| B can open a vanilla chest as well as a custom menu | Claim at the clicked block's exact X, Y, Z and world, lower depth, subdivision, public or group trust, claim mode, staff ignore mode, WG membership | Re-test with GriefPrevention and its required dependencies alone. Correct world or trust settings first. |
| Vanilla chest denied, custom spawner opens | Default spawner use permission and right-click listener | Prioritize S01–S05. Verify storage, XP and money separately. |
| Door works, container denied | Access trust versus container trust, public access grants, iron controls | This can be intended. Define access per action before widening trust. |
| Only one height, side, block type or boundary fails | Claim depth, adjacent half, parent and child claims, vertically bounded regions, exact material, attached entity | Test both halves and both sides of a boundary. Record the target, not just the player's position. |
| Menu still works after revocation | Cached session or delayed callback | Revoke while open and attempt each action. Close and invalidate on denial. |
| Stock vanishes with nobody opening the GUI | Container pipes, hoppers, collector plugins, explosions, cleanup, storage rollback or world edits | Compare block logs with plugin transactions and database snapshots. Vanilla block logging may miss virtual stock. |
| Issue occurs only on the full stack | Conflicting handlers, permissions, load order, plugin version or missing Folia support | Start with the minimum required stack, add providers in pairs, then bisect the remaining plugins on staging. |

## 3. Source findings and fix order

Paths below are relative to `src/main/java/me/better/darkcore/`. **P0** blocks reopening the affected feature. **P1** blocks a general survival rollout. **P2** covers operational hardening. Start with the access decision and spawners together.

| Priority | Evidence in this revision | Dedicated change |
|---|---|---|
| P0 · Claims | `hooks/DarkMCPlaceholderExpansion` uses GriefPrevention for remaining claim blocks. There is no shared GP trust check for custom actions. `hooks/WorldGuardHook.canAccessChest` has no caller and returns true on errors. `isPresent` caches the first result. | Build an action-specific protection service with per-provider decisions, explicit unavailable states and lifecycle invalidation. |
| P0 · Spawners | `spawner/listener/SpawnerBlockListener.onInteract` stacks matching items before the use check. GUI access relies on `darkcore.spawner.use` (default true). Only the break path checks ownership. `SpawnerGuiListener.onClick` resolves a location and performs actions without repeating ownership or land checks. | Gate open, stack, every click and break. Bind the menu to the player and a unique spawner instance. Invalidate existing sessions on change. |
| P0 · Spawner lifecycle | `onPlace` writes storage during the place event. The break path directly replaces the block and distributes contents. The key uses world name and coordinates. `SpawnerProductionTask` works from stored records. | Validate the final event outcome, actual block and world UUID. Reconcile records after rollback or replacement. Make payment, XP and item transfers recoverable. |
| P0 · AutoFarm | `autofarm/listener/AutoFarmHarvestListener.onBreak` runs at LOWEST without ignoring prior cancellation. It pays and changes crops based on named WG region membership. Regrowth only checks for air. | Require an allowed harvest, respect late denials and validate the parcel again at regrowth. Region inclusion only selects eligible farmland. |
| P0 · Drills | `drills/listener/DrillBreakListener` queues neighbors before final cancellation. `util/DarkGuards.mayDrill` already fires a per-target break event and guards some containers. `DrillBreakQueueService` then gives drops and writes air. | Wait for a successful center break. Check every live target and blacklist sensitive blocks before events. Preserve drop controls and prevent duplicate synthetic side effects. |
| P1 · Crates and movement | `crates/listener/CrateInteractListener` uses the registered position, with no hand filter. `gems/PuffGemListener` can act on cancelled interactions. `rtp/service/RtpSearchService` checks terrain. `rtp/queue/RtpQueueService` offsets two players by 1.5 blocks and starts effects without waiting for both results. | Separate public interaction from storage access, check ability restrictions, validate both actual landings and handle partial failures. |
| P1 · Cleanup and integrations | `clearlag/ClearLagTask.shouldRemove` targets boats and carts by class. `hooks/EconomyHook` caches a Vault provider. `hooks/WorldGuardHook` catches query errors. | Preserve valuable entities, refresh provider bindings and make unexpected failures visible. |
| P2 · Dormant paths | `util/sign/SignPromptService` can place a real sign and later remove a replacement sign. No active caller was found in the reviewed source. | Keep disconnected or use a client-only prompt. Require identity checks before cleanup if world writes are ever enabled. |

## 4. Proposed access rules

**Current spawner rule:** The current GriefPrevention claim owner and players with effective build trust can use and break spawners in that claim. In confirmed wilderness any eligible player can use, empty, stack or mine it. The original placer is recorded for limits only. Access or container trust alone is insufficient. Effective build permission includes group and public grants and GP bypasses. Ownerless admin claims and failed or missing provider lookups deny access. WorldGuard, feature permissions, Silk Touch, empty storage and sufficient inventory space still apply.

| Action | Proposed requirements |
|---|---|
| Use door, button, lever or public service | Relevant access trust and WG use/interact decision where applicable. Public service exceptions are bound to a specific service and location. |
| Open ordinary storage or interact with a storage entity | Effective GP inventory permission and WG container access at the target. Keep other lock plugins' vetoes. Never force-open a denied inventory. |
| View, take, collect XP or sell custom stock | Feature permission, current claim owner, build trust or wilderness, GP inventory permission, WG container and interaction checks, valid live session. |
| Drop spawner stock into the world | Same checks as withdrawal plus safe delivery and drop policy. Prefer direct delivery or retained stock on overflow. |
| Place, stack, alter or break a spawner | Feature permission and effective build/break on the affected block. Require current claim ownership, build trust or wilderness. Respect Silk Touch, limits and cancellation. |
| Harvest, replant or drill | Appropriate crop or break/build permission on each affected block, eligible configured area, applicable region flags and any stricter rules. |
| Enter, teleport, fight or use a movement ability | Evaluate entry, exit, PvP and ability restrictions separately. An ordinary GP claim is not automatically a no-entry or no-PvP zone. Exclude claims from random destinations by policy. |
| Recover orphaned property | Explicit logged staff recovery with a reason and destination. No automatic owner reassignment. No bypass via cosmetic rank, creative mode or teleport permissions. |

### Implementation contract

1. Add a small `ProtectionService` and isolated GP and WG adapters. Supply actor UUID, typed action, world UUID, exact coordinates, target ID and original event context. Resolve the **target** or all affected targets, including adjacency, storage entities and vertical boundaries. Never authorize from a cached previous claim alone.
2. Return **allow**, **deny**, **not applicable** or **unavailable**, including provider and reason. Every applicable provider must allow. A denial, a prior cancelled action, a disabled required provider or an unexpected lookup failure stops the custom action before any side effect. Explicitly configured unprotected worlds may use local ownership rules. Log failures with rate limits. Do not freeze unrelated chat or menus.
3. Use the installed GP version's public permission API for the effective claim, including depth, parent and restricted subdivisions, admin claims, groups and public trust. Compare action permissions, not just UUIDs or claim ownership. Management trust alone is not inventory permission. Respect configured claim modes. Test installed forks explicitly.
4. Use WorldGuard's player-aware region queries, applicable flags, priorities, inheritance, global region and region groups. Evaluate WG bypass only for WG. Distinguish no applicable restriction from failed region data. Never let one provider's bypass suppress another's denial. Refresh dependencies on enable, disable or reload.
5. Separate event validation from committing changes. For interactions, inspect block and item use results for the relevant hand. Never un-cancel a denial. For normal block events observe final success at MONITOR without modifying the event there, then verify the actual outcome on the owning region. For custom replacements, check permission before cancelling vanilla behavior, coordinate with other handlers and use a separately cancellable pre-action when needed. If vetoes cannot be honored, skip the replacement.
6. Stamp sessions and delayed jobs with subject, target UUID, world, generation and revision. Recheck distance, live block identity, effective permissions, jail state and revision immediately before committing. Never use a stale index as authority. Re-resolve after teleport, trust changes, reload, chunk unload or reconnect.
7. On Folia, inspect entities on their entity scheduler and blocks on their owning region. Do not read another region's live inventory from a global timer. Use immutable requests, per-object reservations, bounded queues and retirement callbacks. On incomplete handoff, abort or reconcile. Do not hold a global lock across Vault calls, disk writes or scheduler hops.
8. Make transfers idempotent. Reserve stock with an operation ID, persist the intent, deliver once and record the result. Release on definite failure. Quarantine an unknown Vault result for reconciliation instead of retrying payment blindly. Track both stock and currency, including inventory overflow and crashes.

### Crate item editor workflow (deferred)

Start with a working item from the permission and action editor. Hold it in your main hand. Test the original with a permitted and a denied player before importing.

- Use `/crate additem dark` to append a copy with one unit of relative weight. Record the returned index. This requires `darkcore.crate.admin`.
- Use `/crate edititem dark void_walkers hand` to replace an existing named reward while retaining its rarity and odds. Use `/crate edititem dark #0 hand` to replace the first saved in-game reward. Both replacements also require `darkcore.essentials.item`. Substitute your crate and item ID.
- Back up the crate YAML first. Named snapshots override the recipe via `items.<id>.editor-stack`. Remove that field and reload to restore the recipe. Reimport items whose data was already lost.
- The crate copies serialized item data. The supplied source has no identifiable editor for permission and action rules. Confirm the handler is loaded and check for any external per-item records or unique IDs before distributing copies. Keep protected actions disabled if the original and won copies behave differently.

## 5. Acceptance cases and targeted fixes

These are proposed tests, not live results. Keep each test independent. Use A as the placer, B as the visitor and C as a second player. Record inventories, cursor, ground entities, block state, stored items, XP, balance, stats and audit events before and after each run. **Denied** means no private data displayed, no mutation, no consumption, no deferred reward and no misleading success. **Allowed** means exactly one intended effect, including after a restart.

Run the sensitive cases for outsider, access-only, container, build, management-only, public and group trust, owner, offline owner, revoked user, staff with a single bypass, jailed, spectator and creative players. Check both an allowed control and a denied control every time. Repeat on wilderness, ordinary and admin claims, restricted subdivisions, overlapping WG regions, spawn, exact claim edges, below claim depth, negative coordinates, Nether, End and two worlds with the same coordinates.

### C · Combat and plugin ownership

| ID | Scenario | Fix or pass condition |
|---|---|---|
| C01 | Clean boot, old combat config with penalties enabled, full DarkCore reload and RTP reload | No DarkCore combat listener, task, timer, command registration or tab suggestion. `/darkcore reload combat` reports unknown module. Check namespaced commands and any other plugin owning `/combat`. |
| C02 | Melee, bow, trident, pet damage and protected-area cancelled damage, followed by quit, timeout, kick, ban or restart | No DarkCore punishment, forced death, item drop, XP loss or kill reward. Repeat with and without other PvP plugins to identify independent penalties. |
| C03 | Immediately after a hit try RTP, queue, automatic zone, home, pearl, gem and spawn entry | No DarkCore combat timer, lock or barrier. Normal permissions, cooldowns and WG entry rules still apply. Damage during a pending RTP warmup can interrupt it. Test cancelled damage separately and filter it in the warmup listener if it interrupts protected players. |
| C04 | Legitimate kill in arena, protected spawn attack, then quit without dying | Arena awards once, protected damage grants nothing, no extra death on logout. Verify actual PvP protection separately from barrier visuals. Check the independent `killstreak/config.yml` quit setting. |

### S · Claim-based spawners and virtual inventories — P0

| ID | Scenario | Fix or pass condition |
|---|---|---|
| S01 | B right-clicks a stocked spawner inside A's claim with an empty hand, tool, nonmatching item, offhand or while sneaking | Verify /trust permits use and /untrust blocks the next click and pending break. Enforce owner, trust and land policy before playing sounds or building a GUI. No preview, counts, pages or contents revealed. Denied block use must not fall through to vanilla interaction. |
| S02 | B holds the matching spawner, including when use or place permission is denied | Require claim ownership, build trust or wilderness, place, build and stack checks before decrementing the hand. Test full stacks, creative, mismatched mob and rapid repeat. Exactly the accepted amount moves. |
| S03 | A claims a wilderness spawner while B has the inventory open | Reject every subsequent action by B, including queued payouts. Repeat after a claim transfer and in a subdivision. |
| S04 | Break and replace the same block, restore a snapshot, replace a world under the same name, or load a record with no owner | Bind by world UUID, coordinates and generation. Reject stale menus and pause production for unmatched records. Quarantine ambiguous legacy entries for audited recovery. |
| S05 | A and C take the same slot, or one sells while another collects or breaks | Serialize against one record revision. Reject stale pages and indices. Reconcile total items, XP and single payout. Ensure new production cannot be sold from an outdated preview without confirmation. |
| S06 | Full or partially full inventory, disconnected buyer, cancelled drop, failed Vault deposit or crash between deposit and save | Transfer the actual accepted quantity. Leave excess secured. Use a persisted transaction journal and explicit reconciliation for unknown results. Never drop private stock at a fallback player location. |
| S07 | Place denied late, build flag false, cancelled break, silk versus non-silk, exploding block, piston, WorldEdit paste or rollback | No ghost record, duplicate return or production from air. Validate final state on place and removal. Refuse movement or preserve identity through authorized moves. Verify natural spawners independently. |
| S08 | A places in wilderness, B claims the land, transfers to C, then C abandons it | Initially everyone can collect and break. B and then C can do so alongside anyone with current build trust. Abandonment makes remaining stock, XP and the block public immediately. Test a pending sale during each transition. |

### F · AutoFarm and area mining — P0

| ID | Scenario | Fix or pass condition |
|---|---|---|
| F01 | B harvests mature wheat, potato or melon in a named farm overlapping a private claim, restricted subdivision or jail | Skip cancelled events. Require effective permission before payment, changing age, replacing with air or scheduling regrowth. No rewards on denied or immature crops. |
| F02 | A region plugin denies at HIGH or HIGHEST after DarkCore observed the break | Eliminate irreversible work at LOWEST. Confirm successful harvest before issuing custom drops. Count exactly one vanilla or custom reward, never both. |
| F03 | A melon is harvested, then land changes hands, a block is placed and removed, chunk unloads, or the region is redefined | Validate a unique harvest ticket, generation, crop, world and current farm policy at execution. Air alone is insufficient. Cancel stale work on reload. |
| F04 | Polygonal or vertically bounded farm, holes, overlapping deny region, identical region name in another world | Use bounds only to find candidates. Check exact membership and growth rules before tracking and writing. Respect world limits, crop-growth flags and ownership. |
| F05 | Drill centered in wilderness touching another claim, and the inverse with a denied center | A cancelled center queues nothing. For a successful center, allow only independently authorized neighbors. Repeat on all six faces, corners, chunk seams and height limits. |
| F06 | Drill touches a chest (empty or full), shulker, hopper, barrel, sign, spawner, crate, portal, protected ore or custom block | Skip inventories, tile entities and registered plugin blocks before firing synthetic events. Keep the existing spawner blacklist. Explicitly test shulkers, currently exempt from the nonempty container guard. |
| F07 | Trust changes, target replaced, tool expires, player logs out, moves regions or changes worlds before queue drain | Capture expected block state, world, actor, tool and source event. Recheck each at execution. Abort on mismatch, unloaded chunk or unavailable region. No remote deliveries. |
| F08 | Jobs, mcMMO, logging, custom enchants, vein miners and anti-cheat also process breaks | Prefer a supported player-break path. Honor cancelled events and suppressed drops. Avoid recursive area breaks and synthetic rewards. Assert one log, one valid stat increment and one drop stream per successful block. |
| F09 | High-volume mining, queue saturation, full inventory, offhand switch, or simultaneous drills on one block | Bound work per region and actor. Reject new work cleanly when full. Do not pay before successful removal. Verify no duplicates or protected overflow accessible to bystanders. |

### V · Vanilla protection and other plugins

Implemented for staging in V01–V05. Joined chest placement requires storage access on the existing half and matching protection boundaries. The same boundary rule applies to piston heads on extension and all pushed or pulled blocks. This can block legitimate builds across adjacent claims, including claims with the same owner. Test both directions and internal machines. Check lectern removal, cauldrons, entity interactions, and player or projectile damage to display entities and storage vehicles. Environmental damage and third-party automation still need separate testing.


Treat these as compatibility checks. Fix the responsible plugin or permissions first. A global DarkCore listener that cancels every interaction could also break legitimate farms, doors, shops and quests.

| ID | Scenario | Fix or pass condition |
|---|---|---|
| V01 | Single and double chests across a border, trapped chest, barrel, furnace, smoker, brewing stand, shulker, dispenser, dropper, hopper and crafter | **P0.** Deny access if any affected storage side denies. Test both halves and placement joining two containers. Check personal Ender Chest contents separately from permission to use the block. |
| V02 | Lectern book, chiseled bookshelf, decorated pot, shelf, jukebox, campfire, composter, beehive, cauldron, respawn anchor, beacon or vault | Test insert, extract, rotate, bottle, shear, charge and empty-hand variants supported by the installed version. Protect the specific item exchange even when no inventory screen opens. |
| V03 | Armor stand equipment, item and glow frames, paintings, villagers, leads, pets, mounts, pack animals, chest boats and hopper or chest carts | Check entity location and ownership on interact, damage, removal, mount and inventory open. Test moving across the boundary while a menu stays open. |
| V04 | Hoppers above, below or beside a claim, hopper carts, pipes, linked storage, custom collectors and sorting mobs | **P0.** Check source and destination, including actorless transfers and dropped item pickup. Deny unauthorized cross-boundary extraction in the responsible automation plugin. Keep authorized internal systems working. |
| V05 | Buttons, levers, doors, trapdoors, pressure plates, redstone, pistons, slime and honey, dispensers, projectiles | Permit only intended access. Check every moved block and destination. A public button must not expose a private container or move goods out of a claim. |
| V06 | Lava, water, powder snow, buckets, fire spread, lightning, explosions, beds, anchors, TNT carts, crystals, withers, mob grief or falling blocks | Test effects originating inside and outside. Apply protected target rules, including chained causes. Check for retained virtual records or loose drops after damage. |
| V07 | Farmland trampling, bonemeal, tree growth, moss, saplings, stripping logs, path creation, wax, dyes, signs or hanging signs | Check physical, entity and item-use events as well as block breaks. Guard multi-block growth and alternate hands. Verify intentional public paths independently. |
| V08 | Death loot, grave plugin, item magnets, water streams, collection chests and cleanup overlap | Preserve owner-protected drops and graves. Check pickup delay and owner metadata, cleanup exclusions, full inventory and expiry. Permit expected public drops only after their protection expires. |
| V09 | Creative copy, spectator inspection, fake players, disguises, vanished staff or proxy-linked accounts | Enforce real UUID and effective game mode. Do not use nickname, team, IP or rank display as authority. Test Bedrock input if a bridge is installed. |

### I · Integrations, mobility and economic consistency

| ID | Scenario | Fix or pass condition |
|---|---|---|
| I01 | Public crate at spawn, private crate in claim, both hands, selection GUI, revoked permission, full bag or disconnected player | Authorize preview and open separately. Bind to one hand, one session and one crate. Validate again before key consumption and reward. Reject physical container access and refund exactly once on definitive failure. |
| I02 | Puff Gem, double jump, stealth, knockback item, Elytra, pearls, wind charges, spears or maces near spawn, jail or WG boundary | Check cancelled item use, movement restrictions, actual target and applicable ability flags. Distinguish air-use prediction from a denied block use. Avoid applying velocity, damage or cooldown to a denied action. |
| I03 | Home, back, TPA, warp, world spawn or offline teleport to a newly restricted location | Validate current target on completion, including WG entry and exit, jail, world border, solid floor and headroom. Apply explicit private-home policy, including changed trust. Keep staff warmup bypass separate from land bypass. |
| I04 | Random teleport picks a roof, private claim, no-PvP region, unsafe biome, border or partial chunk | Restrict random landings by world and claim policy. Validate actual landing and headroom again after the warmup. Bound retries. No success cooldown on a failed teleport. |
| I05 | RTP queue center is safe but one offset lands in lava, a claim, a protected region or outside the border | Validate both exact footprints and PvP eligibility. Await both teleport results before effects or countdown. If one fails, safely return the other and clean up both sessions. Repeat with a disconnect. |
| I06 | Zone player lacks queue permission, goes AFK or gets jailed during countdown | Enforce eligibility on entry, GUI join and dispatch. Require intentional opt-in for automatic PvP. Clear stale queue entries after reload. AFK rewards need independent zone and eligibility checks. |
| I07 | Jailed player retains a GUI, runs a namespaced alias or uses a portal, mount, pearl, respawn or delayed teleport | Recheck jail state at action time and close restricted menus. Block escape without trapping an authorized release. Test commands via NPC menus and external teleport plugins. |
| I08 | Shop or auction processes shulkers, custom keys, renamed valuables, drills, bound items or stale listing confirmations | Preserve item metadata and lock rules. Check nested contents and plugin-specific identity. Revalidate at purchase. Never process the same close, claim, refund or sale twice. |
| I09 | Two Vault providers register, economy plugin reloads, or service disappears during a sale | Choose one authoritative provider, log its identity and refresh cached services. Fail closed on unavailable balances. Reconcile deposits, refunds, coinflip escrow and payouts across restarts. |
| I10 | Shift, number key, offhand swap, drag across inventories, outside click, double-click collect, creative clone and concurrent close | Use holder and viewer identity, raw top-slot bounds and an allowlist of click types. Deny transfers from display menus. Validate input menus separately and return cursor items exactly once. |
| I11 | Cleanup reaches a named entity, vehicle with passengers, loaded cart, loyalty trident, grave or protected item | Exclude by owner, contents, passengers, metadata, age and world before removal. Test scheduled and manual cleanup with no second cleaner. |
| I12 | Schematic pasted across claims, world unloaded or recreated, rollback restores old storage coordinates | Require explicit administrative authority, preview affected bounds, audit and back up. Invalidate related sessions and reconcile virtual data with physical blocks before resuming production. |
| I13 | Required protection provider is absent, disabled mid-session, incompatible, throwing or returning unavailable region data | **P0.** Stop affected custom actions and workers, close menus, emit one actionable diagnostic and recover only after a successful health check. Verify unaffected features continue. |
| I14 | Folia boundary, high latency, shutdown during work, repeated reload or server crash | No asynchronous access to foreign entities, duplicate timers, stale decisions, orphaned reservations or unbounded queues. Stress concurrent use from two regions and inspect scheduler warnings and tick times. |
| I15 | Import a permission-gated action item via additem and both hand replacements | Compare tags, amount, effects, lore, attributes and editor ID before and after restart, random win and selection. Adding, previewing and winning must never run actions. Verify permitted use runs once and denied use does nothing. Confirm admin hand stays unchanged and duplicate stacks retain separate weights. |
| I16 | Missing permission, invalid ID, oversized stack, or old picker after editing | No unauthorized edit, no stale reward and no key loss. Confirm both admin permissions are required. |
| I17 | Mix a configured weight of 99 with one in-game reward | Confirm a 1% preview and eligibility for both rewards. Explicit zero-weight configured rewards must stay excluded when positive weights exist. |

## 6. Conflict isolation and delivery

Take an exact inventory before comparing runs. Pin the server build, Java version, plugin versions and forks, load order, world claim modes, WG global flags, memberships, group inheritance, per-world permissions, proxy forwarding and offline UUID migration history. Confirm each plugin supports the actual Paper or Folia build. The descriptor's Folia declaration alone cannot establish compatibility.

| Combination to isolate if installed | What to compare |
|---|---|
| GP + permissions plugin (e.g. LuckPerms) | Effective trust, ignored claims, context-specific grants, inherited bypasses and public trust. Capture a permission trace as B. Recheck after promotion and demotion. |
| GP + WorldGuard + WorldEdit | GP allow with WG deny, reverse, both allow, both deny, no applicable region and a failed query. Repeat with a child region and a higher priority deny. Do not solve a conflict by globally allowing build, use or chest access. |
| GP + another claim, team, container lock, shop or stacked-spawner system | Identify who owns each object. A team invitation must not imply land trust. Disable competing handlers on the copy, test both load orders where supported and keep one owner per action. |
| EssentialsX, aliases, menus, NPCs and command dispatchers | Record which plugin actually handles home, back, warp, sell, pay, combat and admin aliases. Test namespaced commands, console-as-player actions and GUI equivalents. A command block list alone cannot enforce inventory protection. |
| PvP managers, GP combat settings, anti-cheat, graves and lifesteal | Repeat C01–C04 with each provider separately. Identify who killed, moved, penalized or rewarded a player. Check safe-zone damage, death drops, flight and false movement alerts. |
| Vault, economy plugins, market, rewards and PlaceholderAPI | Verify balance provider and currency before and after reload. Treat placeholders as display data. The GP remaining-blocks placeholder cannot authorize access. Test unpaid sales and stale GUI prices. |
| CoreProtect or other audit tool, backups and cleanup plugins | Compare world history with virtual inventories and currency. A rollback of blocks alone cannot restore a sale. Exclude private entities from all cleaners and verify ownership after restore. |

### Implementation sequence and release gates

1. **Reproduce and contain.** Establish a baseline on a copy with ordinary accounts. Capture one failing and one passing case for each affected feature. Save a restartable fixture with sanitized IDs. Isolate external conflicts before blaming DarkCore.
2. **Protection service and private spawners.** Unit-test provider decision combinations and role matrices. Add per-action checks to both spawner listeners, invalidate sessions and migrate IDs without discarding stock. Pass S01–S08, V01, V04 and I13 before reopening spawners.
3. **Block mutations.** Refactor farm rewards, crop tracking, regrowth and queued mining together. Add a test plugin that cancels before and after normal handlers and suppresses drops. Pass F01–F09 with no duplicate rewards and no mutation of denied blocks.
4. **Cross-plugin interactions.** Test the remaining vanilla, travel, crate, economy and cleanup cases on each supported production stack. Cover the real claim provider and a second plugin that denies an otherwise allowed event. Run I14 under normal and peak load.
5. **Staged release.** Run C01–C04 on the intended binary, first with staff, then a small ordinary-player group. Confirm no outstanding transfers or unexplained balance, XP, stock or world changes across a restart. Roll out one feature at a time. An unresolved P0 keeps that feature isolated.

**Record per run:** case ID, plugin matrix, world and target ID, actor role, trust and effective permission, action and hand, cancellation and provider decisions, transaction ID, before and after quantities, expected and observed result, evidence, owner and retest status. Keep coordinates and UUIDs in private logs. Rate-limit denials and avoid logging messages, credentials or full item data.

**Stop and roll back** on unauthorized access, duplicated or lost value, an orphaned record, repeated provider errors or a region-thread violation. Close affected menus, stop new actions, snapshot current state, reconcile pending operations, then restore the known-good matching binary and data at a consistent point if required. The original DarkCore JAR restores combat logging. Re-run both positive and negative controls before returning players.

### Evidence for the combat build

The two edited Java classes were incrementally compiled with JDK 25 against the uploaded DarkCore classes and temporary external API signatures. Recompiling both unedited classes first reproduced their original bytes. No temporary signatures were packaged. Only `DarkCore.class`, `rtp/RtpModule.class` and `plugin.yml` changed inside the archive. All 104 other declared commands remain.

A Java harness used the packaged startup code, module registry and RTP lifecycle with simulated Bukkit and other module dependencies. It observed 24 registered modules without the combat module or RTP tag listener at startup, after a module reload and after an RTP reload. The same check rejected the original JAR. These checks do not exercise Minecraft combat, GriefPrevention or WorldGuard on a running server. All 47 acceptance cases above await staging.
