# Run ONLY while the server is stopped. Adds (or replaces) the four rank NPCs on the glass pedestals
# at /warp ranks, plus a two-line hologram above each. Everything else in both files stays as it is.
# The NPCs mirror the viewer's skin. Right click: kit preview. Left click: store link.
param(
  [string]$Holo    = 'C:\SERVER\plugins\FancyHolograms\holograms.yml',
  [string]$NpcFile = 'C:\SERVER\plugins\FancyNpcs\npcs.yml'
)
$ErrorActionPreference = 'Stop'
$utf8 = New-Object Text.UTF8Encoding $false
# npc name, kit, label, colour, glow, price, x, z  (glass block at y 61, NPC stands on top)
$ranks = @(
  @('RANK-SLAYER',      'slayer',      'SLAYER',       '6EC8E6', 'aqua',         'Rs. 699',   -8.5, -56.5),
  @('RANK-BADSHAH',     'badshah',     'BADSHAH',      'E3BD5D', 'gold',         'Rs. 1,299', -2.5, -57.5),
  @('RANK-DOMINATOR',   'dominator',   'DOMINATOR',    'B48CFF', 'light_purple', 'Rs. 1,999',  3.5, -57.5),
  @('RANK-DARKEMPEROR', 'darkemperor', 'DARK EMPEROR', 'FF0000', 'red',          'Rs. 2,999',  9.5, -56.5))

function Remove-Block([Collections.Generic.List[string]]$L, [int]$s) {
  $e = $s + 1; while ($e -lt $L.Count -and $L[$e] -notmatch '^  [^ ].*:\s*$') { $e++ }; $L.RemoveRange($s, $e - $s)
}

# ---- NPCs ----
$N = [Collections.Generic.List[string]][IO.File]::ReadAllLines($NpcFile, [Text.Encoding]::UTF8)
$ids = @{}
foreach ($r in $ranks) {
  $i = $N.IndexOf("    name: $($r[0])")
  if ($i -ge 0) { $s = $i - 1; $ids[$r[0]] = ($N[$s].Trim().TrimEnd(':')); Remove-Block $N $s }
  $id = if ($ids[$r[0]]) { $ids[$r[0]] } else { [guid]::NewGuid().ToString() }; $ids[$r[0]] = $id
  $N.AddRange([string[]]@(
    "  ${id}:", "    name: $($r[0])", '    creator: dcaf7bb0-a300-4402-90e3-25f8369c649a', '    displayName: <empty>', '    type: PLAYER',
    '    location:', '      world: spawn', "      x: $($r[6])", '      y: 62.0', "      z: $($r[7])", '      yaw: 0.0', '      pitch: 0.0',
    '    showInTab: false', '    spawnEntity: true', '    collidable: true', '    glowing: true', "    glowingColor: $($r[4])",
    '    turnToPlayer: true', '    turnToPlayerDistance: 40', '    interactionCooldown: 1.0', '    scale: 1.0',
    '    visibility_distance: 64', '    visibility: ALL',
    '    skin:', '      mirrorSkin: true', '      identifier: MruczekYT', '      variant: AUTO',
    '    actions:', '      RIGHT_CLICK:', "        '1':", '          action: player_command', "          value: kits preview $($r[1])",
    '      LEFT_CLICK:', "        '1':", '          action: player_command', '          value: store'))
}
[IO.File]::WriteAllText($NpcFile, ($N -join "`n") + "`n", $utf8)

# ---- holograms ----
$H = [Collections.Generic.List[string]][IO.File]::ReadAllLines($Holo, [Text.Encoding]::UTF8)
foreach ($r in $ranks) {
  $name = "NPC-$($r[0])"
  $s = $H.IndexOf("  ${name}:"); if ($s -ge 0) { Remove-Block $H $s }
  $H.AddRange([string[]]@(
    "  ${name}:", '    type: TEXT', '    location:', '      world: spawn', "      x: $($r[6])", '      y: 64.3', "      z: $($r[7])", '      yaw: 0.0', '      pitch: 0.0',
    '    visibility_distance: 64', '    visibility: ALL', '    persistent: true', "    linkedNpc: $($r[0])", '    billboard: vertical',
    '    scale_x: 1.0', '    scale_y: 1.0', '    scale_z: 1.0', '    shadow_radius: 0.0', '    shadow_strength: 1.0', '    text:',
    "    - '&#$($r[3])&l$($r[2]) &f%player_name%'",
    "    - '&7$($r[5])'",
    '    text_shadow: true', '    see_through: false', '    text_alignment: center', '    update_text_interval: 5000', '    background: transparent'))
}
[IO.File]::WriteAllText($Holo, ($H -join "`n") + "`n", $utf8)
"rank NPCs and holograms written"
