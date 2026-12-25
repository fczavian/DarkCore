# Adds NPCs (copied from the archive's NPCs for their skins) and holograms to the LIVE files,
# keeping everything already there (in-game changes included). Existing entries with the same
# name are replaced. Run ONLY while the server is stopped. Save as UTF-8 with BOM.
param(
  [switch]$WithWelcome,
  [string]$Archive = 'C:\Users\bette\AppData\Local\Temp\claude\s\973914505269\scratchpad\archive-holo\npcs.yml',
  [string]$Holo    = 'C:\SERVER\plugins\FancyHolograms\holograms.yml',
  [string]$NpcFile = 'C:\SERVER\plugins\FancyNpcs\npcs.yml'
)
$ErrorActionPreference = 'Stop'
$utf8 = New-Object Text.UTF8Encoding $false

# name, archive NPC (skin), command, label, colour, glow, x, y, z, yaw
# Pads at the foot of the stairs: CREDITSHOP on yellow, KEYMERCHANT on green. Use -WithWelcome to also rewrite HOLO-WELCOME.
$add = @(
  ,@('SELL', 'MARKET', 'sellgui', 'SELL ITEMS', '90FB00', 'green', 39.5, 59.0, 40.5, 180, '')
)
$welcome = @(
  "    - '&#0BE1FB&lDARKMC'",
  "    - '&7ꜱᴜʀᴠɪᴠᴀʟ'",
  "    - '&r'",
  "    - '&fWelcome! Start with &#0BE1FB/kits &fand &#0BE1FB/rtp'",
  "    - '&fNew here? Read the &#0BE1FB/guide'",
  "    - '&r'",
  "    - '&7play.darkmc.fun'"
)

function Split-Blocks([string[]]$lines, [string]$keyRx) {
  $blocks = [ordered]@{}; $cur = $null
  foreach ($l in $lines) {
    if ($l -match $keyRx) { $cur = $Matches[1]; $blocks[$cur] = [Collections.Generic.List[string]]::new() }
    if ($null -ne $cur) { $blocks[$cur].Add($l) }
  }
  return ,$blocks
}
function Holo($name, $x, $y, $z, [string[]]$text, $link, $scale, $billboard) {
  $l = @("  ${name}:", '    type: TEXT', '    location:', '      world: spawn', "      x: $x", "      y: $y", "      z: $z", '      yaw: 0.0', '      pitch: 0.0',
    '    visibility_distance: 64', '    visibility: ALL', '    persistent: true')
  if ($link) { $l += "    linkedNpc: $link" }
  $l += @("    billboard: $billboard", "    scale_x: $scale", "    scale_y: $scale", "    scale_z: $scale", '    shadow_radius: 0.0', '    shadow_strength: 1.0', '    text:') + $text +
    @('    text_shadow: true', '    see_through: false', '    text_alignment: center', '    update_text_interval: -1', '    background: transparent')
  return ,([Collections.Generic.List[string]]$l)
}

# ---- holograms ----
$hl = [IO.File]::ReadAllLines($Holo, [Text.Encoding]::UTF8)
$holos = Split-Blocks ($hl | Select-Object -Skip 2) '^  ([^ ].*):\s*$'
foreach ($n in $add) {
  $name, $src, $cmd, $label, $col, $glow, $x, $y, $z, $yaw = $n
  $holos["NPC-$name"] = Holo "NPC-$name" $x ($y + 2.3) $z @("    - '&#$col&l$label'", "    - '&f&o(/$cmd)'", "    - '&r'", "    - '&#$col▶ &fClick to Interact &#$col◀'") $name 1.0 'vertical'
}
if ($WithWelcome) { $holos['HOLO-WELCOME'] = Holo 'HOLO-WELCOME' 0.5 66.5 0.5 $welcome $null 1.0 'center' }
$out = @('version: 2 # DO NOT CHANGE', 'holograms:'); foreach ($k in $holos.Keys) { $out += $holos[$k] }
[IO.File]::WriteAllText($Holo, ($out -join "`n") + "`n", $utf8)
"holograms: $($holos.Count) total"

# ---- NPCs ----
$arch = Split-Blocks ([IO.File]::ReadAllLines($Archive, [Text.Encoding]::UTF8)) '^  ([0-9a-f-]{36}):\s*$'
$byName = @{}; foreach ($k in $arch.Keys) { $nm = ($arch[$k] | Where-Object { $_ -match '^    name: ' } | Select-Object -First 1) -replace '^    name: ', ''; $byName[$nm] = $k }
$live = Split-Blocks ([IO.File]::ReadAllLines($NpcFile, [Text.Encoding]::UTF8) | Select-Object -Skip 1) '^  ([0-9a-f-]{36}):\s*$'
foreach ($n in $add) {
  $name = $n[0]
  foreach ($k in @($live.Keys)) { if ($live[$k] | Where-Object { $_ -eq "    name: $name" }) { $live.Remove($k) } }
}
$out = @('npcs:'); foreach ($k in $live.Keys) { $out += $live[$k] }
foreach ($n in $add) {
  $name, $src, $cmd, $label, $col, $glow, $x, $y, $z, $yaw, $type = $n
  if (-not $byName.ContainsKey($src)) { "MISSING archive NPC $src"; continue }
  $inLoc = $false; $inAct = $false
  foreach ($l in $arch[$byName[$src]]) {
    if ($l -match '^  [0-9a-f-]{36}:\s*$') { $out += "  $([guid]::NewGuid()):"; continue }   # always a fresh id, never the archive's
    if ($l -match '^    location:') { $inLoc = $true; $out += $l; continue }
    if ($inLoc -and $l -match '^      (world|x|y|z|yaw|pitch): ') {
      $k = $Matches[1]; $v = switch ($k) { 'world' { 'spawn' } 'x' { $x } 'y' { $y } 'z' { $z } 'yaw' { $yaw } 'pitch' { 0.0 } }
      $out += "      ${k}: $v"; continue
    }
    $inLoc = $false
    if ($l -match '^    name: ') { $out += "    name: $name"; continue }
    if ($type -and $l -match '^    type: ') { $out += "    type: $type"; continue }
    if ($l -match '^    glowing: ') { $out += '    glowing: true'; continue }
    if ($l -match '^    glowingColor: ') { $out += "    glowingColor: $glow"; continue }
    if ($l -match '^    visibility_distance: ') { $out += '    visibility_distance: 64'; continue }
    if ($l -match '^    actions:') { $inAct = $true; $out += $l; continue }
    if ($inAct -and $l -match '^          value: ') { $out += "          value: $cmd"; continue }
    if ($l -notmatch '^      |^        |^          ') { $inAct = $false }
    $out += $l
  }
}
[IO.File]::WriteAllText($NpcFile, ($out -join "`n") + "`n", $utf8)
"npcs: " + ((Select-String $NpcFile -Pattern '^    name: (.+)$' | ForEach-Object { $_.Matches[0].Groups[1].Value }) -join ', ')
