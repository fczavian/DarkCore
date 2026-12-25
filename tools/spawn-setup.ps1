# Run ONLY while the server is stopped (FancyHolograms / FancyNpcs rewrite their files on shutdown).
#  1. holograms.yml: %razecore_...% -> %darkcore_...%, leaderboard holograms scaled to 2,
#     and one NPC-<NAME> label hologram per NPC below (linked, so it follows the NPC).
#  2. npcs.yml: the spawn NPCs, built from the archive's NPCs (same skins and settings),
#     placed on the spawn's lamp spots, coloured with each feature's prefix colour.
# Save as UTF-8 with BOM.
param(
  [string]$Archive = 'C:\Users\bette\AppData\Local\Temp\claude\s\973914505269\scratchpad\archive-holo\npcs.yml',
  [string]$Holo    = 'C:\SERVER\plugins\FancyHolograms\holograms.yml',
  [string]$Npcs    = 'C:\SERVER\plugins\FancyNpcs\npcs.yml'
)
$ErrorActionPreference = 'Stop'
$utf8 = New-Object Text.UTF8Encoding $false
$ly = 60.0625   # standing on a carpet that sits on a lamp

# name, archive NPC to copy (skin/type), command, label, colour, glow colour, x, y, z, yaw
$spots = @(
  # RTP pads in the plaza
  ,@('RTP',             'RTP',       'rtp',             'RANDOM TELEPORT',  '94FF05', 'green',       -40.5,  59.0,  -5.5, -90)
  ,@('RTPQUEUE',        'RTPQUEUE',  'rtpqueue',        'RTP QUEUE',        'FF003E', 'red',         -40.5,  59.0,   6.5, -90)
  # auction side (orange, red, purple, green, purple)
  ,@('COINFLIP',        'GAMES',     'coinflip',        'COINFLIP',         'FFFA00', 'yellow',     -41.5,  $ly,   35.5, -90)
  ,@('DRILLSHOP',       'MARKET',    'drillshop',       'DRILL SHOP',       'FF003E', 'red',        -45.5,  $ly,   31.5, -90)
  ,@('AUCTION',         'AUCTION',   'ah',              'AUCTION',          '55FFFF', 'aqua',       -47.5,  $ly,   27.5, -90)
  ,@('STATS',           'STATS',     'stats',           'STATISTICS',       '00FF7F', 'green',      -48.5,  $ly,   23.5, -90)
  ,@('SHARDSHOP',       'SHARDSHOP', 'shardshop',       'SHARD SHOP',       '8B04FB', 'dark_purple',-48.5,  $ly,   19.5, -90)
  # shop side (red, yellow, green; purple and the big red one are free for later)
  ,@('KILLREWARDS',     'BOUNTY',    'killrewards',     'KILL REWARDS',     'FF0000', 'red',        -48.5,  $ly,  -18.5, -90)
  ,@('PLAYTIMEREWARDS', 'DAILY',     'playtimerewards', 'PLAYTIME REWARDS', 'FFFA00', 'yellow',     -48.5,  $ly,  -22.5, -90)
  ,@('SHOP',            'SHOP',      'shop',            'SHOP',             '08FB33', 'green',      -47.5,  $ly,  -26.5, -90)
  # centre lamps (facing the RTP gate: DISCORD right, STORE left; VOTE and GUIDE behind)
  ,@('DISCORD',         'DISCORD',   'discord',         'DISCORD',          '8C9EFF', 'blue',         -5.5,  62.0,  -5.5,  90)
  ,@('STORE',           'STORE',     'store',           'STORE',            'FFAA00', 'gold',         -5.5,  62.0,   6.5,  90)
  ,@('VOTE',            'VOTE',      'vote',            'VOTE',             '90FB00', 'green',         6.5,  62.0,  -5.5, -90)
  ,@('GUIDE',           'GUIDE',     'guide',           'GUIDE',            '0BE1FB', 'aqua',          6.5,  62.0,   6.5, -90)
)

function Split-Blocks([string[]]$lines, [string]$keyRx) {
  $blocks = [ordered]@{}; $cur = $null
  foreach ($l in $lines) {
    if ($l -match $keyRx) { $cur = $Matches[1]; $blocks[$cur] = [Collections.Generic.List[string]]::new() }
    if ($null -ne $cur) { $blocks[$cur].Add($l) }
  }
  return ,$blocks
}

# ---- 1. holograms ----
$lines = [IO.File]::ReadAllLines($Holo, [Text.Encoding]::UTF8) | ForEach-Object { $_.Replace('%razecore_', '%darkcore_') }
$holos = Split-Blocks $lines '^  ([^ ].*):\s*$'
foreach ($b in 'HOLO-BALANCE', 'HOLO-KILLS', 'HOLO-DEATHS', 'HOLO-BLOCKMINED', 'HOLO-PLAYTIME') {
  if ($holos.Contains($b)) { for ($i = 0; $i -lt $holos[$b].Count; $i++) { if ($holos[$b][$i] -match '^    scale_[xyz]: ') { $holos[$b][$i] = $holos[$b][$i] -replace ': .*$', ': 2.0' } } }
}
# drop NPC label holograms whose NPC is not placed (they would float on their own)
$keep = @($spots | ForEach-Object { "NPC-$($_[0])" })
foreach ($k in @($holos.Keys)) { if ($k -like 'NPC-*' -and $k -notin $keep) { $holos.Remove($k) } }
foreach ($n in $spots) {
  $name, $src, $cmd, $label, $col, $glow, $x, $y, $z, $yaw = $n
  $holos["NPC-$name"] = [Collections.Generic.List[string]]@(
    "  NPC-${name}:", '    type: TEXT', '    location:', '      world: spawn', "      x: $x", "      y: $($y + 2.3)", "      z: $z", '      yaw: 0.0', '      pitch: 0.0',
    '    visibility_distance: 64', '    visibility: ALL', '    persistent: true', "    linkedNpc: $name",
    '    billboard: vertical', '    scale_x: 1.0', '    scale_y: 1.0', '    scale_z: 1.0', '    shadow_radius: 0.0', '    shadow_strength: 1.0',
    '    text:', "    - '&#$col&l$label'", "    - '&f&o(/$cmd)'", "    - '&r'", "    - '&#$col▶ &fClick to Interact &#$col◀'",
    '    text_shadow: true', '    see_through: false', '    text_alignment: center', '    update_text_interval: -1', '    background: transparent')
}
foreach ($k in @($holos.Keys)) { for ($i = 0; $i -lt $holos[$k].Count; $i++) { if ($holos[$k][$i] -match '^    visibility_distance: ') { $holos[$k][$i] = '    visibility_distance: 64' } } }
$out = @('version: 2 # DO NOT CHANGE', 'holograms:'); foreach ($k in $holos.Keys) { $out += $holos[$k] }
[IO.File]::WriteAllText($Holo, ($out -join "`n") + "`n", $utf8)
"holograms: $($holos.Count) total, razecore left = $((Select-String $Holo -Pattern '%razecore_' | Measure-Object).Count)"

# ---- 2. NPCs ----
$arch = Split-Blocks ([IO.File]::ReadAllLines($Archive, [Text.Encoding]::UTF8)) '^  ([0-9a-f-]{36}):\s*$'
$byName = @{}; foreach ($k in $arch.Keys) { $nm = ($arch[$k] | Where-Object { $_ -match '^    name: ' } | Select-Object -First 1) -replace '^    name: ', ''; $byName[$nm] = $k }
$out = @('npcs:')
foreach ($n in $spots) {
  $name, $src, $cmd, $label, $col, $glow, $x, $y, $z, $yaw = $n
  if (-not $byName.ContainsKey($src)) { "MISSING archive NPC $src"; continue }
  $inLoc = $false; $inAct = $false
  foreach ($l in $arch[$byName[$src]]) {
    if ($l -match '^    location:') { $inLoc = $true; $out += $l; continue }
    if ($inLoc -and $l -match '^      (world|x|y|z|yaw|pitch): ') {
      $k = $Matches[1]; $v = switch ($k) { 'world' { 'spawn' } 'x' { $x } 'y' { $y } 'z' { $z } 'yaw' { $yaw } 'pitch' { 0.0 } }
      $out += "      ${k}: $v"; continue
    }
    $inLoc = $false
    if ($l -match '^    name: ') { $out += "    name: $name"; continue }
    if ($l -match '^    visibility_distance: ') { $out += '    visibility_distance: 64'; continue }
    if ($l -match '^    glowing: ') { $out += '    glowing: true'; continue }
    if ($l -match '^    glowingColor: ') { $out += "    glowingColor: $glow"; continue }
    if ($l -match '^    actions:') { $inAct = $true; $out += $l; continue }
    if ($inAct -and $l -match '^          value: ') { $out += "          value: $cmd"; continue }
    if ($l -notmatch '^      |^        |^          ') { $inAct = $false }
    $out += $l
  }
}
New-Item -ItemType Directory -Force (Split-Path $Npcs) | Out-Null
[IO.File]::WriteAllText($Npcs, ($out -join "`n") + "`n", $utf8)
"npcs: $((Select-String $Npcs -Pattern '^    name: ' | Measure-Object).Count) placed: " + (($spots | ForEach-Object { $_[0] }) -join ', ')
