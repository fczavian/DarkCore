# DarkCore • Crates, item editing and duels

## Crates

Open `/crate manage` to choose a crate, or use `/crate manage dark` with `darkcore.crate.admin`. Replace `dark` with the actual crate name. Create a new crate with `/crate create dark` if needed.

- Click a stack in your inventory to copy it into rewards. This keeps your original item.
- Click a reward to take a copy, edit its rarity, set its chance, move it or confirm removal. Taking a copy needs one free slot and keeps the reward in the crate.
- Move lets you choose a destination reward on any page. Slots refer to the ordered rewards, starting at #0.
- While moving a reward, click an inventory stack to insert before the selected position or choose Cancel move.
- Set a percentage on the first sign line, such as 12.5. Other rewards keep their relative weights. Changing another percentage later can change the earlier percentage. A single positive reward must stay at 100%. Choice crates skip random odds.
- Rarity controls the label and announcement category independently of the roll weight. Choose a preset or enter a custom rarity ID.
- The chest opens the public preview. Arrows change pages.

| Command | Result |
| --- | --- |
| `/cratepreview dark` | Preview without consuming a key. Requires `darkcore.crate.preview`, granted by default. |
| `/crate preview dark` | Admin preview |
| `/crate additem dark` | Append a copy of the main-hand stack |
| `/crate additem dark hand 0` | Insert the held stack first |
| `/crate add item dark diamond 1` | Insert one diamond second |
| `/crate additem dark @blade 0` | Enable the configured item named blade as the first reward |
| `/crate moveitem dark 2 0` | Move the third reward to the first position |
| `/crate removeitem dark 0` | Remove the first reward |

Positions are zero-based reward indexes, independent of decorative GUI slots. Add at any existing index or immediately after the last reward. Manual rewards use the existing default weight. Removing a named reward sets its reward flag to false and preserves the definition and rarity. Add it back with `@id`. Existing `/crate edititem` uses configured IDs or `#0`, `#1` for the manual rewards only.

Crate definitions live in `crates/data/<name>.yml`. Successful edits write the file before publishing the refreshed crate. A stale selection cannot claim a removed reward. Reopen an old preview to see changes. The separate key store is unchanged.

The default special announcement is three centered lines. In `crates/config.yml`, `Announce.crates` defaults to dark and `Announce.rarities` to epic and legendary. Existing custom templates are preserved. Use a multiline YAML string for `Announce.message` or `Announce.messages.<crate>`. Supported placeholders include `%player%`, `%crate%`, `%rarity%` and `%item%`.

## Held items

Hold the stack in your main hand. Use `/item gui` with `darkcore.essentials.item`. Choose an icon and type the requested text on the sign. Use the amplifier value, one less than the displayed level.

| Command | Result |
| --- | --- |
| `/item rename &b&lSky Boots` | Bold aqua name |
| `/item rename reset` | Restore the default name |
| `/item customeffect add jump_boost 1` | Jump Boost II |
| `/item customeffect add jump_boost 2` | Change to Jump Boost III |
| `/item customeffect list` | Inspect stored amplifiers |
| `/item customeffect remove jump_boost` | Remove Jump Boost |
| `/item customeffect clear` | Clear custom effects |
| `/item click right spawn` | Run /spawn on right-click |
| `/item click left balance` | Run /balance on left-click if your server provides it |
| `/item click right clear` | Clear the right-click binding. Substitute left for the other side. |

Effects refresh on equipped armor, a main-hand non-armor item or offhand shield. Existing set bonuses still apply. An effect can linger briefly after removal. Click bindings consume one item per redemption. See below.

## Duel setup

Use a dedicated arena away from spawn, storage and other protected areas. Manual arenas can opt into region linking with duels.worldguard-manual-arenas set to true and compatible WorldEdit and WorldGuard plugins. The default is false. Generated maps always use DarkCore regions. With optional linking enabled, DarkCore creates a cuboid named `darkcore_duel_<name>` matching the selected corners and allows PvP, normal hunger drain, block placement and breaking, item drops and pickups there. The plugin enforces its own match restrictions. Other protection plugins and WorldGuard priorities may still affect gameplay.

Use `/duel admin` with `darkcore.duel.admin` (OP by default). The axes record corners at your feet. The anvil prompts for the name. Select the new arena, set a spawn at each end using the beds and enable it using the lever.

1. Stand at the lowest corner and run `/duel admin pos1`.
2. Stand at the diagonally opposite upper corner and run `/duel admin pos2`. Include the entire floor, walls, and ceiling. Allow at least seven blocks per axis and space inside the two-block shell.
3. Run `/duel admin create ruins`.
4. Stand on safe, solid ground facing the opponent and run `/duel admin spawn1 ruins`. Repeat at the other end with `/duel admin spawn2 ruins`.
5. Run `/duel admin preview ruins` for corner coordinates and boundary particles. Leave the arena before queuing.
6. Run `/duel admin enable ruins`.

Other actions are `/duel admin list`, `manage ruins`, `disable ruins`, `stop ruins`, and `delete ruins` after the same `/duel admin` prefix. Deletion requires confirmation and removes the linked WorldGuard region. Arena settings live in `duels/arenas.yml`. The default `duels.max-arenas` in the main config is 10.

## Playing

Players receive `darkcore.duel` by default. Use `/duel` to choose a player or accept a pending invite. Send `/duel <player>` and click Accept or use `/duel accept` within 30 seconds. `/queue` joins or leaves matchmaking. Use `/queueleave` to exit the queue without toggling it back on. Waiting players are paired in order when a ready arena becomes available.

**Bring your own gear. Death or disconnect during combat drops your inventory.** Enter in Survival mode and on foot. During a fight only `/leave` is allowed. One player requests a draw and the opponent agrees by typing `/leave`. The same person cannot approve their own request.

The winner has 300 seconds to collect drops, or can finish immediately with `/leave`. DarkCore's own ClearLag skips protected arena drops. Third-party cleanup plugins require their own exclusions. The server removes unclaimed drops, returns players to the Essentials spawn (or primary world spawn), and restores the pre-match block snapshot before reuse.

The outer two block layers are protected. Ordinary blocks can be placed and broken inside. Arena blocks yield no farming drops. Containers, falling blocks, multi-block placements, fire, explosives and fluid changes are restricted. Ender pearls sink near the boundary with splash particles and do not place water.

The arena uses an in-memory block snapshot with tile states. It does not export a WorldEdit file. Stop active matches and wait for reset before restarting or reloading. A crash can interrupt cleanup. Back up the world and test with disposable gear on a staging server first.

## Stackable vouchers

Hold an item or stack of paper. Bind one command to the stack.

- `/item cmds right admin money give %player% 5000` runs as the console.
- `/item cmds right admin lp user %player% parent add vip` requires LuckPerms and an existing vip group.
- `/item cmds left player spawn` uses the holder’s normal permissions.
- `/item cmds right clear` removes the right-click binding from the held item. It does not revoke copies.

The existing `/item click` spelling also works. Player mode is the default. `admin` and `console` require both `darkcore.essentials.item` and `darkcore.essentials.item.admin`. Grant console issuance only to trusted server administrators. Recipients need no editor permissions. In the item GUI, prefix the command with `admin ` for console mode.

Copies, restored items and crate rewards can reuse the same binding ID. Each redemption consumes one physical item before dispatch. Old spent markers are ignored. Keep the .active files in `plugins/DarkCore/vouchers/`. Clear an existing binding before changing it. Legacy items without IDs need rebinding.

Use the main hand on air or a block. Missing commands and denied base permissions leave the item intact. A command can still fail after dispatch. Check logs before compensating a player. Restrict inventory restoration, export and item copying to trusted staff because copied rewards can be redeemed again.

## Sneak invisibility

Hold the item and run `/item customeffect sneak invisibility 4 20`. Both values are seconds (1–3600). Start sneaking while holding or wearing the item to gain four seconds of vanilla invisibility. Armor and held items remain visible. The 20-second cooldown begins on activation and is shared across the player's copies, including after reconnecting. If multiple items qualify, the main hand takes priority, followed by offhand and armor.

Use `/item customeffect list` to inspect it, `/item customeffect sneak clear` to remove only the sneak effect, or `/item customeffect clear` to clear all custom effects.
