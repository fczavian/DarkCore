# Replaces the shared "DARKMC »" prefix with each module's own label (KITS, CLEANER, SHOP...)
# in a light hex colour. Labels come from the same line in the pre-restyle backup; lines with
# no label there use the folder's default. Usage: .\prefixes.ps1 -Root <dir> -Backup <dir> [-Java]
# Save as UTF-8 with BOM.
param([Parameter(Mandatory)][string]$Root, [Parameter(Mandatory)][string]$Backup, [switch]$Java)
$ErrorActionPreference = 'Stop'
$utf8 = New-Object Text.UTF8Encoding $false
$DARK = '&#E50000&lDARKMC &8» '

$colour = @{
  'AFKZONE'='C4A7FF'; 'AUCTION'='FFD166'; 'COSMETICS'='FF9AE6'; 'CHAT GAMES'='7CF5B0'; 'MSG'='8EC5FF'; 'CHAT'='8EC5FF'
  'CLEANER'='FFB86B'; 'COINFLIP'='FFE27A'; 'COMBAT'='FF7B7B'; 'CRATE'='B9A7FF'; 'DRILLS'='9AD0FF'; 'ECONOMY'='7CF5A0'
  'ITEM'='A0E7FF'; 'HOME'='A7F3D0'; 'STREAK'='FF9F6B'; 'KITS'='89DDFF'; 'TELEPORT'='7FFFD4'; 'RTPZONE'='7FFFD4'
  'SHOP'='9BF6A0'; 'SPAWNER'='FFAB91'; 'GEMS'='8BE9FD'; 'AUTOFARM'='9BF6A0'; 'SERVER'='A0E7FF'; 'SOCIALS'='95A5FF'
  'CREATIVE'='C3B1FF'; 'MACE'='C3B1FF'; 'ELYTRA'='C3B1FF'; 'COOLDOWN'='C3B1FF'; 'WIND CHARGE'='C3B1FF'; 'SPEAR'='C3B1FF'
  'KILLS'='FF8A8A'; 'LEADERBOARD'='FFD580'; 'PROTECTION'='C3B1FF'; 'WORLDS'='A0E7FF'; 'PUNISH'='FF8A8A'
}
$folderDefault = @{
  'afkzone'='AFKZONE'; 'auction'='AUCTION'; 'chatcolor'='COSMETICS'; 'tag'='COSMETICS'; 'chatgames'='CHAT GAMES'; 'chats'='CHAT'
  'clearlag'='CLEANER'; 'coinflip'='COINFLIP'; 'combat'='COMBAT'; 'crates'='CRATE'; 'drills'='DRILLS'; 'drill'='DRILLS'
  'economy'='ECONOMY'; 'essentials'='SERVER'; 'homes'='HOME'; 'home'='HOME'; 'killstreak'='STREAK'; 'killmessages'='KILLS'
  'kits'='KITS'; 'kit'='KITS'; 'rtp'='TELEPORT'; 'shop'='SHOP'; 'spawners'='SPAWNER'; 'spawner'='SPAWNER'; 'gems'='GEMS'
  'autofarm'='AUTOFARM'; 'socials'='SOCIALS'; 'protection'='PROTECTION'; 'leaderboard'='LEADERBOARD'
}
$labelRx = '(?:&#[0-9A-Fa-f]{6}|&[0-9a-fk-or])+(?:&l)?([A-Z][A-Z +]{1,14}?)\s*&[78]\s*[▶»]'

function Prefix([string]$label) {
  if (-not $colour.ContainsKey($label)) { $label = 'SERVER' }
  "&#$($colour[$label])&l$label &8» "
}

$changed = 0
$pattern = if ($Java) { '*.java' } else { '*.yml' }
Get-ChildItem $Root -Recurse -Filter $pattern | ForEach-Object {
  $rel = $_.FullName.Substring($Root.Length).TrimStart('\')
  $lines = [IO.File]::ReadAllLines($_.FullName)
  if (-not ($lines -match [regex]::Escape('DARKMC &8» '))) { return }
  $old = if (Test-Path "$Backup\$rel") { [IO.File]::ReadAllLines("$Backup\$rel") } else { @() }
  # folder default: first path part that is a known module (resources: top folder; java: package dir)
  $def = 'SERVER'
  foreach ($part in $rel.Split('\')) { if ($folderDefault.ContainsKey($part)) { $def = $folderDefault[$part]; break } }
  for ($i = 0; $i -lt $lines.Count; $i++) {
    if ($lines[$i] -notlike "*$DARK*" -and $lines[$i] -notlike '*&#E50000&lDARKMC &8»*') { continue }
    $labels = @()
    if ($i -lt $old.Count) {
      $labels = @([regex]::Matches($old[$i], $labelRx) | ForEach-Object { $_.Groups[1].Value.Trim() } | Where-Object { $_ -notin 'DARKMC', 'LIFESTEAL' })
    }
    $st = @{ n = 0 }
    $lines[$i] = [regex]::Replace($lines[$i], '&#E50000&lDARKMC &8» ?', {
      param($m)
      $label = if ($st.n -lt $labels.Count) { $labels[$st.n] } else { $def }
      $st.n++
      $p = Prefix $label
      if ($m.Value.EndsWith(' ')) { $p } else { $p.TrimEnd() }
    })
  }
  [IO.File]::WriteAllLines($_.FullName, $lines, $utf8); $changed++
}
"$changed file(s) given module prefixes under $Root"
