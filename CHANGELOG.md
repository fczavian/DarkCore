## Inventory Restore - XP and Clears

- New backups restore levels, bar progress and total XP. Older files leave XP unchanged. Shulker exports copy only items.
- Open Clears or /invview clear <player>. With Inventory Restore enabled, DarkCore saves before /clear [player], /clearinventory, /ci and /clearinv. Clearing leaves XP untouched.
- Failed writes and changes to inventory or XP cancel the clear. A snapshot may remain after cancellation. Empty inventories are skipped except for undo when replacing existing XP.
- Vanilla namespaced clears, selectors, item filters and clears by other plugins bypass this backup path.

## Public chat previews and slain messages

- Type [item] to share the main-hand item with a hover tooltip and clickable preview. [inv] and [inventory] show equipment, offhand, storage and hotbar. [ec] shares the Ender Chest. [ping] shows color-coded latency in brackets such as [42 ms]. Inventory and Ender Chest hovers include occupied slot counts.
- Sharing a held shulker box or bundle with [item] displays its name and opens a read-only snapshot of the contents. Shulkers retain their slot layout. Large bundles have page controls. Only the held container is expanded.
- Previews are read-only snapshots. Links expire after two minutes, on disconnect, on chat reload or when displaced by newer shares. The cache holds 256 links. Up to five placeholders expand per public chat message.
- The darkcore.chats.preview permission defaults to everyone. The /chatpreview command requires a generated link ID. Public icons exclude nested container contents, book pages and plugin data. Oversized tooltips fall back to the base item.
- Player kills show the weapon name with a hover tooltip when available for direct attacks, arrows and thrown tridents. Empty hands and indirect deaths omit the suffix.

## Crate editor, teleport requests and duel queue

- /crate manage opens a crate selector. Manage individual rewards, take clean copies, choose rarities, edit weighted percentages, move across pages and confirm removal.
- /tpa, /tpahere and /tpaccept use green and red shulker buttons. Click Accept in chat to review the matching request or Decline to reject it. Damage closes open teleport menus.
- TPA sound feedback covers opening menus, sending and receiving requests, accepting, declining, toggling requests, cancellation, errors, countdown and arrival. Only the involved players hear the cues.
- /queue announces waiting players with a clickable join prompt. Immediate matches skip the announcement. Repeat announcements are limited to one per player every 30 seconds while online.

## Back teleport and backup compatibility

- /back checks the original location first, then searches nearby generated chunks within five blocks on each horizontal axis. The fallback checks safe footing, headroom, world borders and land permissions. The original warmup remains.
- Inventory previews no longer compare backup length with the staff inventory size. Older snapshots are normalized in memory. New saves explicitly capture 36 storage slots, four armor slots and offhand.
- /inventoryrestore opens the staff dashboard. View lists players with unexpired backups. /inventoryrestore view <player> and /inventoryrestore <player> open categories directly.
- /inventoryrestore reload refreshes the retention setting. Requires darkcore.invrestore.reload and restore access. First-level suggestions show subcommands only.

## Shared voucher IDs and sneak invisibility

- Voucher copies and stacks now use one physical item per redemption. Previous spent markers no longer invalidate other copies. Keep the original server-side binding files.
- Ignore duplicate main-hand interactions during the same tick. Restored items and crate copies are valid rewards again.
- Added /item customeffect sneak invisibility 4 20 for four seconds of invisibility and a 20-second cooldown per player. Use /item customeffect sneak clear to remove it.

## Single-use item commands

- Added /item cmds left|right with player and admin execution. /item click remains an alias. Console issuance requires darkcore.essentials.item.admin in addition to item editing, both OP by default.
- Each binding gets a unique server-side ID. Redeeming one copy spends all copies, including restored items. Issue vouchers individually. Old reusable bindings must be reissued.
- A valid claim consumes the held item before dispatch. Missing commands, denied base permissions, invalid IDs and stacked vouchers do not consume it. Downstream command failures require staff review.
- Keep plugins/DarkCore/vouchers/ with server data. See docs/Crates-Items-Duels.md for examples and migration instructions.

## Inventory history and crate previews

- Updated inventory menus with category icons, UTC timestamps, a separate equipment row and hotbar, and confirmation details for restore and export.

- Open /invview [player] or /invrestore [player] for categories, or use /invview <death|quit|world|save|undo|all|last> [player]. /invsave [player] adds a manual entry. Use /invview all <name> for names that match a category.
- Browse 45 entries per page, newest first in UTC. Empty inventories are skipped, including manual saves and safety copies. Equipped armor and offhand items count as inventory. Deaths that change worlds use one pre-death backup listed under both Death and World change. Offline lookup requires a cached player profile.
- DarkCore imports its previous death, save and undo entries when players join. History is stored in plugins/DarkCore/invrestore/<uuid> with seven-day retention by default. Set invrestore.retention-days in config.yml before startup to keep backups longer. Expired files are removed on startup and hourly, including offline players.
- Confirm replacement for online players with darkcore.invrestore.restore. DarkCore saves the nonempty current inventory, checks for changes, clears all slots and restores storage, hotbar, worn armor and offhand in place. Busy, failed or interrupted operations can leave a safety copy.
- darkcore.invrestore.export (OP by default) allows copying backups into shulkers in the staff inventory from the history GUI. Existing shulkers are delivered separately. The whole delivery must fit.
- History is reusable. Restoring or exporting can create duplicate items. Restrict both permissions to trusted staff. Death drops and XP are unchanged.
- Public crate previews now have previous and next arrows for overflow rewards, including weighted crates.

## Inventory recovery

- Staff can use /invsave [player], /invview <death|save|undo> [player] and /invrestore <death|save|undo> [player]. Omit the online player name for yourself.
- Permissions darkcore.invrestore.save, darkcore.invrestore.view and darkcore.invrestore.restore default to OP. Restore includes its own confirmation preview. Give restore only to trusted staff.
- Stores the latest nonempty death without keepInventory, manual save and undo in the player's persistent data. Includes inventory, armor and offhand. Does not change XP, ender chest or dropped items.
- Confirming replaces inventory, consumes a death or manual snapshot and keeps the displaced inventory as undo. Undo swaps with the current inventory. Saving again replaces the manual save.
- Rejects stale previews and restores during trade, duel, death, open containers or cursor use. Logs saves and successful restores to the server console.
- Back up existing InvRestore data before removing the standalone plugin to avoid conflicting aliases. Old encrypted saves are separate. Recover needed inventories with the original plugin before switching.
- Check death drops and looted items before restoring to avoid creating duplicate items.

## Duel exit

- /leave returns the winner or both players in an agreed draw to spawn, including staff. Countdown cancellation and automatic staff bypass are unchanged.

## Free spectator camera

- /spectate <player> teleports once in spectator mode. Click Leave spectator in chat or run /spectate to return to spawn. Removed sneak menu and target camera lock.

## Tall duel boundaries and staff bypass

- All ten maps include perimeter walls and a double barrier roof 350 blocks above player spawn height, capped by the world height in DarkCore.
- Startup upgrades existing generated arenas where protection and overlap checks allow. New barriers only fill air. Back up the world before upgrading.
- OPs and darkcore.duel.admin bypass player restrictions and bystander eviction. Voluntary matches still process results and block resets.

## Open arenas and spectator exit

- Sneak or use /spectate without arguments to open the spectator menu. Click redstone in position nine to return to spawn in your previous game mode. This replaces /spectate off.
- All ten generated maps have open skies with perimeter barriers. On the next match, existing generated maps clear interior barriers from the top two layers before the arena snapshot.
- Pearls and players can travel above arena height within the side boundaries. Block editing remains confined to the original build area.

## Spectating, arena hunger and spear controls

- Operators and holders of darkcore.spectate can use /spectate <player> and /spectate off. Return state survives reconnects. If the original world is unloaded, return uses the primary spawn.
- Spawn hunger protection skips registered duel arenas and WorldGuard regions arena and spawn-arena. Reload replaces the previous listener.
- Minecraft handles spear jabs and charges. Custom item click commands skip spears. Explicit spear region restrictions remain.

## Spawn PvP and spear charging

- Spawn now defaults to PvP enabled and applies the Minecraft PvP gamerule on load. On the first update, older spawn-world sections are migrated to pvp: true. Later edits are preserved.
- Permitted spear right-clicks start native item use. Region restrictions, cooldowns and item-use denials remain in effect.

## Duel exit commands

- Added /queueleave for all players and kept /leave public. /darkcore:leave also works in the arena.

## Duel teleport fix

- Direct challenges and queued matches use a five-second stand-still countdown. Both players must be alive, grounded, on foot and in Survival.
- Moving or failing a startup check cancels the duel with a reason. A failed teleport returns a transferred player to their previous location. The fight begins after both assigned spawns are verified.

## Public commands and arena editor

- /sit, /lay, /top, /playtime, /duel, /queue and /leave are public by default. Explicit permission denials still apply to joining duels and using utility commands.
- Queue status stays on the action bar until exit or matchmaking. Removed repeated gear-loss warnings from duel messages and menus.
- /map editor opens the staff arena dashboard with arena status, spawn coordinates, preview, spawn editing and confirmed removal.

## Arena boundaries

- Updated all ten maps with two bedrock layers, two barrier roof layers and sealed perimeter walls. Protected the curved boundaries and retained editable interiors for duel participants.
- /map registers the named DarkCore arena and both spawns without creating a WorldGuard region. Optional manual arena linking defaults to off.

## Arena pack and combat restrictions

- Added ten Sponge v2 schematics and /map <name> for duel admins. The command checks empty space, places the arena, registers facing spawns and enables the arena.
- Added PvP tagging to duel requests, acceptance and queue handling. Combat clears existing invitations and queue positions. The current match still supports /leave.
- See [map placement and themes](docs/Duel-Maps.md).

## Crate management, item editing and duels

- Added /crate manage, /cratepreview and positioned reward creation and moves. Reward changes refresh the active crate after saving. Configured rewards stay removed after reload and retain their editable definitions.
- Added three-line special win messages for random and selection rewards, /item gui and left/right click commands using the holder's permissions.
- Added player and admin duel menus, matchmaking, challenges, arena boundaries, WorldGuard linking, mutual draws and a 300-second protected loot period. Players use their own gear. Death and logout during fights drop inventory.
- Added per-match block snapshots, item cleanup and a reset lock. Stop matches before maintenance.
- See [Crates, items and duels](docs/Crates-Items-Duels.md) for commands, setup and limitations.

## Long-distance trading

- /trade <player> now sends invitations across Folia regions and worlds. Each player's GUI, held items and XP are handled on their own region.
- Added simulated checks for successful remote settlement, repeated delivery attempts and a disconnect between the two players' checks.

## Held trade items and amount entry

- Offering a stack removes it immediately. Click it on the left to take it back. Cancellation returns held items. If inventory space runs out, free space and use /trade to recover saved items. Login also retries pending returns.
- Money accepts whole units and shorthand such as 24k, 1.5K and 2m. XP still uses whole points.
- Insufficient money or XP appears in the trade window. Both players hear the standard level-up sound on completion.

## Combat and trade interactions

- A combat hit on a player cancels active trades for the victim and the responsible player, including projectile shooters. Cancelled hits are ignored.
- Sneak-right-click with either hand and any held item. Trade invitations and acceptance have distinct sounds. The player permission remains enabled by default.
- Auction shulkers show only the right-click preview hint. Right-click also previews shulkers in My Items. Shift shortcuts still work.

## Trade safety and interface

- Each player sees their own offer on the left. Sneak-right-click a player to invite them, then use the chat Accept button or /trade accept <player>.
- Offer changes invalidate the countdown. Disconnects and closed windows cancel the session. Insufficient space, money or XP keeps the offers open for correction and requires new confirmations.
- Added rollback for interrupted transfers and a simulated regression check in tools/TradeChecks.ps1.
- Operators and darkcore.trade.admin holders can use /trade admin list, /trade admin inspect <player> and /trade admin cancel <player>.

## Trade and spawner repairs

- Use /trade while looking at a player within six blocks, or /trade <player>. The recipient can use /trade within 30 seconds to accept. On Folia both players must stay in the same ticking region.
- Left-click inventory stacks to offer them, then click your offered stacks to remove them. The default limit is 12 stacks per side (trade.max-items in config.yml, 1–12). Permission darkcore.trade defaults to everyone.
- Click the gold nugget or XP bottle to enter whole money units or XP points on the first sign line. Zero clears the offer. Both players click red concrete to start a five-second countdown. Editing either side clears both confirmations.
- Closing or leaving cancels the trade. Items remain in place until the final inventory, XP and money checks pass.
- Spawner XP repairs main hand, offhand and worn armor in that order, even without Mending. Each XP repairs up to two durability on one item. Leftover XP goes to the player.

# DarkCore 1.0.5 • Top countdown and sleeping appearance

- `/top` waits five seconds for everyone, including operators and players with warmup bypass permissions. The existing movement limit applies. The command checks permission again and scans the current column when the countdown ends. Other teleport commands retain their existing delay settings.
- Barrier blocks, air and bedrock cannot serve as landing surfaces. A barrier occupying the player's feet or head space still blocks that landing.
- `/lay` now shows a temporary sleeping mannequin with the player's profile and skin layers. The real player stays in place with a short invisibility effect that refreshes while lying down. No bed is placed and no spawn point is changed. Players who are already invisible or vanished must become visible first.
- Sneak, move, take damage, teleport or repeat the command to stand. Vanishing also ends the pose. The sleeping model does not copy equipment. Check the appearance with armor and custom skins on your server.

No permission or configuration changes are required. Replace the old JAR while the server is stopped and restart.

Changed files under `src/main/java/me/better/darkcore/essentials/` are `EssentialsModule.java`, `command/PublicCommand.java`, `command/RestCommand.java` and `service/TeleportService.java`. Other changes are in `src/main/resources/plugin.yml`, `tools/PublicCommandChecks.java` and this changelog.

The command tests check barrier exclusion and the fixed delay requested by an operator. In-game pose rendering, movement cancellation and actual teleport timing require a live server.

---

# Previous DarkCore 1.0.5 • Public Essentials commands

This build includes the previous TPA and shulker preview update. Back up the server data, stop the server, replace the old DarkCore JAR and restart. No new dependencies or configuration reset are needed.

All eight commands are available to players by default. Each permission can be denied individually.

| Command | Permission | Effect |
| --- | --- | --- |
| `/sit` | `darkcore.essentials.sit` | Sit on the ground using a temporary invisible seat. |
| `/lay` | `darkcore.essentials.lay` | Lie down in a sleeping pose without a bed. |
| `/top` | `darkcore.essentials.top` | Travel up to the highest suitable surface in your column. |
| `/ping` | `darkcore.essentials.ping` | Check your latency in milliseconds. |
| `/coords` | `darkcore.essentials.coords` | See your current world and block coordinates privately. |
| `/compass` | `darkcore.essentials.compass` | See which of eight directions you face. |
| `/biome` | `darkcore.essentials.biome` | Identify the biome at your feet. |
| `/playtime` | `darkcore.essentials.playtime` | Read your Minecraft playtime in days, hours and minutes. |

Sneak or repeat a rest command to stand up. Movement ends the lying pose. Taking damage, teleporting and logging out also end resting.

`/top` skips air, bedrock and hazardous floors. It requires two clear blocks above the surface, respects destination access checks and stays below the Nether roof. It never searches below the player's feet. Because this is public, players can use it to reach rooftops wherever entry is allowed.

### Changed files

Java paths are relative to `src/main/java/me/better/darkcore/essentials/`. Updated `EssentialsModule.java` and added `command/PublicCommand.java` and `command/RestCommand.java`. Also updated `src/main/resources/plugin.yml` and `CHANGELOG.md` and added `tools/PublicCommandChecks.java`.

### Verification

Compiled 302 source files with Java 25 against Paper API 1.21.11. The compiler reported 27 warnings and zero errors. The new checks cover permission defaults, compass directions, playtime conversion and unsafe floor exclusions. Live player poses, dismounts, protected areas and terrain still need in-game verification.

---

# Previous DarkCore 1.0.5 • Teleport requests and auction shulker previews

Back up your server data, stop the server, replace the existing DarkCore JAR and restart. Existing configurations use the built-in defaults for missing message and preview keys. No new dependencies or permissions are required.

## Teleport requests

- `/tpa` and `/tpahere` now resolve the destination after the countdown. The traveler must still stay within the warmup movement limit.
- If the exact position lacks safe footing, DarkCore checks block centers under the target's footprint, up to 1.5 blocks below their feet. Hazard, headroom, world border, visibility and entry checks still apply. The server can still cancel teleports during combat.
- Different messages explain when a target becomes unavailable, the landing is unsafe, access is restricted or the server cancels a teleport. Unexpected asynchronous teleport failures are logged.
- Confirmation menus use the configured button slots and apply only to the displayed request. Expired, replaced or already handled requests cannot be accepted. Logging out clears pending requests. Disabling incoming requests clears the current one and tells future senders that requests are disabled.

## Auction house

- Shift + left-click a shulker for an 80-tick preview, about four seconds at 20 TPS. Shift + right-click opens a pinned preview or pins an open quick preview. Hover over the contents to inspect item details. Ordinary right-click on a main listing still opens the persistent preview.
- Shift previews work in the main auction, search results, admin view, and My Items listings and item claims. They display copies of up to 27 items. The Back button restores your previous view. A quick preview's timer leaves other menus alone.
- These controls work with the unmodified client. Keyboard-only hover shortcuts are unavailable to the plugin.

## Files changed

Java files below start at `src/main/java/me/better/darkcore/`.

- `essentials/command/TpaCommand.java`, `essentials/gui/TpaMenuGui.java`, `essentials/listener/EssentialsPlayerListener.java`, `essentials/listener/TpaGuiListener.java`, `essentials/service/TeleportService.java`, `protection/SafeTravel.java`
- `auction/gui/AuctionGui.java`, `auction/gui/AuctionGuiListener.java`
- `src/main/resources/essentials/messages.yml`, `src/main/resources/auction/menu/main.yml`, `src/main/resources/auction/menu/myitems.yml`
- `tools/TpaChecks.java`, `tools/PreviewChecks.java`, `CHANGELOG.md`

## Verification

Built with Java 25 against Paper API 1.21.11. The compiler reported 27 warnings and no errors. Parsed 92 packaged YAML files. Added standalone checks for block-edge coordinates, stale and duplicate confirmations, logout cleanup, shulker detection, preview timeout and pin state. No live multiplayer server was available to verify the original intermittent failure, GUI input, real terrain or interactions with other plugins.

---

# Previous DarkCore 1.0.5 • Stacked spawner holograms

- Aim at the cage you want to inspect. The selected label moves above stacked cages, including cages in the adjacent row that would cut through the text. Moving the label keeps it linked to the original cage and its own XP and inventory.
- If a ceiling or another block prevents the text from fitting, the selected cage's stats appear in the action bar while you point directly at it. This shares the action bar with other server messages. The fallback uses the configured lines and colors, with blank rows removed.
- The plugin rechecks clearance during scheduled spawner updates. Removing the obstruction restores the normal label. The check considers the configured height and line count, including blank lines, and looks up to 24 blocks above the cage.

Replace the previous JAR while the server is stopped and restart. No configuration changes, new dependencies, permissions or data migration are required.

Changed files are `src/main/java/me/better/darkcore/spawner/service/SpawnerProductionTask.java`, `tools/SpawnerLabelChecks.java` and `CHANGELOG.md`.

The automated checks cover clear space, stacked and adjacent rows, low ceilings, taller labels and vertical target selection. Check actual rendering and action bar messages in game, especially with custom fonts or unusually long lines.

---

# Previous DarkCore 1.0.5 • Hopper controls, XP and hologram visibility

Back up your data, stop the server, replace the old DarkCore JAR and start the server. No new permissions, dependencies or database changes are required. The plugin appends the missing hopper section and XP multiplier to existing standard spawner configs without replacing custom values.

## Settings

Edit `plugins/DarkCore/spawners/config.yml` and run `/spawners reload`.

```yaml
xp-multiplier: 10.0
hopper:
  enabled: true
  interval-ticks: 20
  amount: 64
```

- Set `hopper.enabled` to `false` to disable extraction. Normal loot production continues.
- Lower `interval-ticks` for faster transfers. The minimum is 4 ticks. At 20 TPS, 10 ticks is half a second. The interval controls the scan schedule. The existing spawner processing budget, chunk availability and pending saves can slow individual transfers.
- `amount` limits how many items a hopper can receive per visit, from 1 to 320. One transfer can use multiple stored stacks. Only accepted items are deducted. Redstone locks and protection boundaries still apply.
- `xp-multiplier` scales each mob's base XP. The result is rounded to the nearest whole XP per spawner and multiplied by the stack count, subject to the existing XP storage cap. Use 1 for the base rate or 0 to pause XP generation. Newly created spawner items show the adjusted rate.

## Hologram visibility

Each player sees one DarkCore spawner label at a time. Aim at a spawner to select it. When the crosshair falls between spawners, the plugin favors a nearby block close to the viewing direction. Selection updates every five ticks within 24 blocks. Players can inspect different spawners at the same time. Existing hologram formatting, position and enable settings still apply.

## Verification

Compiled 300 Java sources with Java 25 against Paper API 1.21.11. The compiler reported 27 warnings and zero errors. Parsed all 92 packaged YAML files and checked the new defaults. Automated tests covered a row of nine spawners, depth ordering, targets behind the viewer, XP multipliers, capped storage, partial transfers and limits across stacks.

Live client rendering, simultaneous viewers, actual hopper timing, reload and redstone behavior still need an in-game check.

## Modified files

- Under `src/main/java/me/better/darkcore/spawner/` the changes are in `SpawnerConfig.java`, `SpawnerItemFactory.java`, `model/MobDefinition.java` and `service/SpawnerProductionTask.java`.
- Also updated `src/main/resources/spawners/config.yml`, `tools/SpawnerLabelChecks.java` and `CHANGELOG.md`.

---

# Previous DarkCore 1.0.5 • Spawner storage, hoppers and homes

Back up your plugin data, stop the server, replace the existing DarkCore JAR and start the server. No database reset is required. The plugin version and permission defaults are unchanged.

## What changed

- `/spawners list <player>` filters the admin browser by placer UUID. It accepts online players and names in the server cache. Refresh, pagination and totals retain the filter. Use `/spawners list` for all locations. The existing permission is `darkcore.spawner.admin`.
- The spawner browser first checks above the spawner, then searches loaded space within three blocks. Clicking an entry still checks its block identity, permission, border and entry restrictions. Missing spawners, blocked landings, denied access and cancelled teleports have distinct messages.
- Home safety checks now run when saving a home, including admin placement. Saved homes use their exact coordinates after the existing countdown and access checks. If terrain changes later, the plugin does not check footing again. Reset any home that has become hazardous.
- XP per production cycle is the mob's configured `exp.amount` × 10 × stack size. Stored XP is capped at `exp.max` × stack size, with zero meaning unlimited. Existing stored balances remain intact. A base rate of 15 gives 150 XP per cycle or 450 for a stack of three, subject to the cap.
- Item capacity is `production.max-slots` × stack size. Each spawner still rolls its own drops. The hologram counts items and shows the maximum using the stack sizes of stored items and the largest configured drop size for empty slots. A three-stack with 45 slots per unit and standard 64-item drops holds 8,640 items.
- An enabled hopper directly below a loaded spawner receives up to one stored stack per scheduled visit. Full hoppers leave items in storage. Partial transfers leave the remainder. Redstone locks and claim and region boundaries are respected. XP stays in the spawner. Transfers reserve storage before delivery. An interrupted transfer can leave a pending record for manual reconciliation after a crash.

## Hologram settings

Edit `plugins/DarkCore/spawners/config.yml` and run `/spawners reload`. Existing standard configs receive the missing section automatically. Colors support legacy formatting and hex codes. Use empty lines for individual gaps. Height is measured in blocks above the top face. Spacing adds blank rows between each pair of lines. The display has a transparent background and no shadow.

```yaml
hologram:
  enabled: true
  height: 0.25
  spacing: 0
  lines:
    - '&#64E9FF&l%mob_name% &#FFD166&l%amount%x'
    - '&#78F5AA&lXP &f%xp%&7/&f%max_xp%'
    - '&#FFC66D&lɪᴛᴇᴍѕ &f%items%&7/&f%max_items%'
```

## Build and checks

Compiled 300 Java sources against Paper API 1.21.11 using JDK 25. The compiler reported 27 warnings and zero errors. Parsed 92 packaged YAML files and checked the hologram settings and plugin permissions. The standalone spawner checks cover label replacement, XP scaling, capacity, and simulated full, partial and complete hopper transfers.

No live server was available. Check home placement and return, protected regions, name filtering, hologram rendering, blocked spawner landings and real hopper behavior on staging before deploying.

## Modified files

Java paths are relative to `src/main/java/me/better/darkcore/`.

- `spawner/SpawnerConfig.java`, `spawner/command/SpawnerCommand.java`, `spawner/gui/SpawnerBrowser.java`, `spawner/gui/SpawnerGui.java`, `spawner/model/MobDefinition.java`, `spawner/service/SpawnerProductionTask.java`
- `homes/command/HomeCommand.java`, `homes/service/HomeService.java`, `homes/service/HomeTeleportService.java`
- `src/main/resources/plugin.yml`, `src/main/resources/spawners/config.yml`, `tools/SpawnerLabelChecks.java`, `CHANGELOG.md`

---

# Previous DarkCore 1.0.5 • Spawner browser, holograms and vanish

Built from `DarkCore-main (2).zip`. Back up the plugin data, stop the server, replace the previous JAR with `build/DarkCore.jar` and start the server. Keep existing configs and storage.

## Using this build

- Run `/spawners` or `/spawners list` in game. The existing `darkcore.spawner.admin` permission defaults to operators and also grants give and reload. Each page holds 45 DarkCore locations. Each entry shows mob, stack size, placer, world and XYZ. If the player's name is unavailable, the entry shows their UUID or Unknown. Arrows switch pages. The compass shows totals and refreshes the list.
- Left-click an entry to load the existing chunk and teleport above the spawner. DarkCore checks the permission, block identity, landing space and access restrictions. Unavailable worlds, unsafe landings and missing or mismatched spawners can prevent travel. Legacy records may require an authorized interaction to link the block first.
- Loaded, linked spawners display a bold cyan name and gold stack count above a separate XP and storage section. XP shows the configured cap or ∞. Storage shows item count and occupied slots out of total slots because stacks can have different limits. Labels refresh on the existing spawner schedule and are not saved in world data.
- Operators and players with `darkcore.essentials.vanish.see` can see DarkCore-vanished players in the world, Tab, `/online` and teleport suggestions. Normal players cannot target them through DarkCore's teleport commands. Teleporting still needs the usual command permissions. After changing staff permissions, rejoin to refresh world and Tab visibility. Other plugins can independently control visibility.

## Verification

Compiled 300 Java files using JDK 25 and Paper API 1.21.11 with 27 warnings and no errors. Checked 380 packaged classes by count, parsed all 92 YAML files and checked permission defaults and command registration. The 16 standalone checks cover spawner labels and mob displays, vanish permissions with proxy players, auctions and recovery, crates, homes, protection, random teleportation, messages, sales, storage and travel.

Live multiplayer testing remains outstanding. On staging, check navigation with more than 45 locations, teleport with clear and blocked landings, collect XP and items, stack and break a spawner, then unload and reload its chunk. Compare world visibility, Tab and both arguments of `/tp` as an operator and a regular player during vanish and after reconnecting.

## Files changed in this update

Java paths start at `src/main/java/me/better/darkcore/`.

- `spawner/SpawnerModule.java`, `spawner/command/SpawnerCommand.java`, `spawner/gui/SpawnerBrowser.java`, `spawner/listener/SpawnerBlockListener.java`, `spawner/listener/SpawnerGuiListener.java`, `spawner/model/SpawnerData.java`, `spawner/service/SpawnerProductionTask.java`
- `essentials/EssentialsModule.java`, `essentials/command/OnlineCommand.java`, `essentials/command/TeleportCommand.java`, `essentials/command/TpaCommand.java`, `essentials/command/UtilityCommand.java`, `essentials/listener/EssentialsPlayerListener.java`, `essentials/listener/TpaGuiListener.java`
- `src/main/resources/plugin.yml`, `src/main/resources/spawners/config.yml`, `tools/SpawnerLabelChecks.java`, `tools/VanishChecks.java`, `CHANGELOG.md`

---

# Previous DarkCore 1.0.5 update

This build keeps the existing plugin version and permissions. The installable file is `build/DarkCore.jar`. Back up your plugin data, stop the server, replace the old JAR and start the server. No database migration or config reset is required for these changes.

## Auction house

| Command | Behavior |
| --- | --- |
| `/ah admin` | Opens a paged admin view. Left-click a listing to review its removal. Confirm to transfer the item to the admin's inventory. Cancel to return to the admin view. |
| `/ah admin remove <id>` | Uses the same confirmation screen. Permission, availability and free storage space are checked before removal. |
| `/ah admin reload` | Reloads auction settings, menus and messages and reschedules expiry checks without reconnecting the database. |
| `/ah admin abar` | Toggles server-wide chat and action bar announcements for successful new listings. The choice survives reloads and restarts. |
| `/ah search <name>` | Opens a purchasable list of matches. Search is case-insensitive and matches both materials and custom display names. Try `diamond sword` or `diamond_sword`. |

Search results stay filtered while paging, previewing a shulker, visiting My Items and returning from a purchase confirmation. Click **Refresh** to show all listings from page one. An empty search result shows a message.

The existing permissions are `darkcore.auction.use` and `darkcore.auction.admin`. The announcement toggle is off on fresh installs. Older configs retain their existing listing action bar behavior until the first toggle. The toggle saves `action-bar.listing-announcements` in `auction/config.yml`. Existing formats and the separate purchase action bar setting are preserved.

The new default uses cyan for the auction heading, white for the seller, gold for the item and green for the price. A typical message reads **AUCTION » Trader listed 3x Diamond for $1,234**. Cancelled or rejected listings do not broadcast.

## Spawners

Players without build trust in a protected claim or subdivision now see **⚠ This spawner is protected.** in red when they try to open, stack or break the spawner. Claim permissions are unchanged.

Opening and closing storage play Ender Chest sounds. Page changes, refresh, sale, collecting one stack, collecting all items and collecting XP use the spawner sound settings. Empty or unsuccessful actions give a low note. Internal redraws suppress the close sound. The bulk collection button still transfers items into the player's inventory and retains overflow in storage.

New defaults in `spawners/config.yml` include page turns, `sounds.spawner-close` and `sounds.error`. Existing custom settings remain in effect. Set a sound's `sound` field to `''` to silence it.

## Bans

`/ban <player> [reason]` and `/tempban` use Minecraft's profile ban list through [Paper's profile ban API](https://jd.papermc.io/paper/1.21.11/org/bukkit/ban/ProfileBanList.html). The plugin verifies the native ban before announcing success and scheduling the kick. The existing self, operator and known-player checks remain in place.

DarkCore records UUID, name, reason, staff, creation time, expiry and active status in `database/essentials/punishments.db` under the plugin's data folder. A replacement ban retires the previous active record and keeps its history. A failed history write is reported separately from a failed Minecraft ban. Use **`/unban <player>`** to clear both the native entry and DarkCore's login restriction.

## Crate configuration

Removed the single stray `{}` line from bundled `crates/keys.yml`. All five key definitions are unchanged. Existing files on servers are untouched. If an already installed copy has the same parse error, remove only the standalone `{}` preceding `dark:` from that file.

## Spawner warning update

Recompiled the two changed classes for Java 25 against Paper 1.21.11 using Eclipse Compiler for Java. A separate Java 21 test build verified the red formatting and the fallback for unrelated denials. The server JAR targets Java 25. The full checks below were run before this text update.

## Original build and verification

- Compiled all 299 Java sources from scratch with JDK 25 and `--release 25`. The packaged build uses Paper API 1.21.11. A separate compilation passed against Folia API 26.3.build.30-stable from the POM. The project's 26 removal warnings also appeared in the baseline build.
- Used `javac` and `jar` with the server and plugin APIs on the compile classpath. No new runtime dependencies were added. No previous classes, mock classes or external API JARs were bundled.
- Verified the plugin descriptor, aliases, ban permission and 378 Java 25 class files. All 92 YAML resources parsed with duplicate keys rejected and matched the source files byte for byte.
- All 14 bundled check programs passed, including 18 spawner displays, SQLite rollback and crash recovery, replay protection and 20 races with 16 buyers per listing. The spawner display check now handles spaces in Windows paths.
- Temporary MockBukkit checks covered search and navigation, purchases, inventory capacity, confirmation and permission revocation, toggle persistence, announcement recipients and rejected listings. They also covered native ban rejection, kicking, temporary bans, SQLite reconnects, replacement history, unbanning, sound selection and suppression during redraws.
- The simulation supplied a profile ban list, scheduler adapters, a mock Vault service and an XP receiver. No live Paper or Folia server was started. Client audio, real claim providers, live economy integration, native `banned-players.json` writes and reconnect behavior still require a server check.

## Files changed

Java paths below are relative to `src/main/java/me/better/darkcore/`.

| Area | Files |
| --- | --- |
| Claim protection | `hooks/GriefPreventionHook.java` |
| Auction | `auction/AuctionCommand.java`, `auction/AuctionConfig.java`, `auction/AuctionMessages.java`, `auction/AuctionModule.java` |
| Auction menus | `auction/gui/AuctionGui.java`, `auction/gui/AuctionGuiListener.java`, `auction/gui/ConfirmGui.java` |
| Moderation | `essentials/service/ModerationService.java`, `essentials/storage/PunishmentStorage.java` |
| Spawners | `spawner/SpawnerConfig.java`, `spawner/gui/SpawnerGui.java`, `spawner/listener/SpawnerBlockListener.java`, `spawner/listener/SpawnerGuiListener.java`, `spawner/util/SoundSpec.java` |
| Shared utilities | `util/ModuleConfig.java`, `util/async/OptimizedStorage.java` |

Resources under `src/main/resources/` include `auction/config.yml`, `auction/menu/main.yml`, `auction/messages.yml`, `crates/keys.yml`, `essentials/messages.yml`, `plugin.yml` and `spawners/config.yml`. Also updated `tools/SpawnerDisplayChecks.java` and added this changelog.
