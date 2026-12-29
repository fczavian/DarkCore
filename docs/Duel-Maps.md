## Ten ready-to-play maps

As an operator or a player with `darkcore.duel.admin`, fly over an empty area in a void world. Face the build direction and run `/map briar`. Use `/map` to list names or tab-complete a theme.

The plugin checks a 73 × 38 × 73 volume. Its **bottom center** is 44 blocks ahead of you in a cardinal direction, level with your feet. Keep the full volume clear of blocks, claims, other arenas and spawn. Leave at least 73 blocks between arena centers along one horizontal axis. Do not build in the area during placement. An interruption during placement can leave partial blocks.

The plugin uses the bundled schematics directly. After placement it registers an arena under the map name, sets two facing spawn points 46 blocks apart, saves the named DarkCore region in duels/arenas.yml and enables matchmaking without creating a WorldGuard region. Each name can be registered once. The default arena limit of ten includes existing manual arenas. Use `/duel admin preview briar` to check coordinates. Deleting a map registration leaves the physical build and any existing WorldGuard region untouched.

New maps have a double bedrock base, a double invisible barrier roof and sealed upper walls. During a fight the two participants may PvP and place or break ordinary blocks inside the 28-block radius, above bedrock and below the roof. Existing protection plugins can still deny actions. To obtain the new physical layers on a previously pasted map, paste the updated schematic in a fresh location after retiring its old registration. Updating the JAR alone does not rebuild terrain.

| Command | Theme |
| --- | --- |
| `/map briar` | Mossy fortress, leafy battlements and green flags |
| `/map sunspire` | Sandstone palace, copper domes and sun mosaic |
| `/map glacier` | Snowfield, ice spires and frosted waves |
| `/map inferno` | Nether-brick bastion and blackstone forge |
| `/map sakura` | Cherry courtyard and tiered roofs |
| `/map atlantis` | Prismarine rotunda and sea lanterns |
| `/map eclipse` | Obsidian court with purple crystal towers |
| `/map foundry` | Copper industrial yard with tuff chimneys |
| `/map citadel` | Quartz and lapis castle with blue flags |
| `/map badlands` | Layered red mesa and cactus silhouettes |

The standalone files are Sponge v2 schematics. Importing them manually with WorldEdit only places blocks. Use DarkCore's `/map` for automatic arena registration.

### Combat lock

A successful PvP hit outside a duel tags both players, including projectile hits. The duration comes from `combat.duration` in the combat configuration, default 15s. Each hit refreshes the timer. Tagged players cannot challenge, accept, use duel management or join matchmaking. Entering combat clears queued entries and outstanding invites. During a match `/leave` remains available for the draw and loot rules.


## Arena editor

Use /map editor with darkcore.duel.admin. Choose an arena and click the colored concrete to view coordinates or the beds to change a spawn. Stop an active match before deleting its registration. Deleting the registration leaves the arena blocks in place.
