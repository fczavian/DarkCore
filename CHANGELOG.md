# DarkCore 1.0.5 update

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
