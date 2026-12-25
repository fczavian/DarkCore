# Sets every "&#HEX&lLABEL &8»" prefix to the colour in $colour (RazeCore's original palette).
# Usage: .\recolour.ps1 -Root <file|dir> [-Include *.yml,*.java,*.ps1]   (UTF-8 with BOM)
param([Parameter(Mandatory)][string[]]$Root, [string[]]$Include = @('*.yml', '*.java', '*.ps1'))
$ErrorActionPreference = 'Stop'
$colour = [ordered]@{
  'AFKZONE'='814BFF'; 'AUCTION'='55FFFF'; 'COSMETICS'='FF003E'; 'CHAT GAMES'='33FF9C'; 'MSG'='55FFFF'; 'CHAT'='55FFFF'
  'CLEANER'='FF3333'; 'COINFLIP'='FFFA00'; 'COMBAT'='FF0000'; 'CRATE'='9554FF'; 'DRILLS'='FF003E'; 'ECONOMY'='FFFF55'
  'ITEM'='00DAFC'; 'HOME'='49FF82'; 'STREAK'='FF003E'; 'KITS'='FFFF55'; 'TELEPORT'='49FF82'; 'RTPZONE'='49FF82'
  'SHOP'='08FB33'; 'SPAWNER'='FF003E'; 'GEMS'='00DAFC'; 'AUTOFARM'='90FB00'; 'SERVER'='3DA5FF'; 'SURVIVAL'='0BE1FB'; 'SOCIALS'='8C9EFF'
  'CREATIVE'='FF003E'; 'MACE'='FF003E'; 'ELYTRA'='FF003E'; 'COOLDOWN'='FF003E'; 'WIND CHARGE'='FF003E'; 'SPEAR'='FF003E'
  'PROTECTION'='FF003E'; 'KILLS'='FF0000'; 'LEADERBOARD'='FFFA00'; 'WORLDS'='3DA5FF'
  'VAULT'='90FB00'; 'KOTH'='FFAA00'; 'RESTORE'='55FFFF'; 'REWARDS'='FFFA00'; 'KEYSHOP'='9554FF'
}
$utf8 = New-Object Text.UTF8Encoding $false
$labels = ($colour.Keys | Sort-Object Length -Descending | ForEach-Object { [regex]::Escape($_) }) -join '|'
$rx = "(?:&#[0-9A-Fa-f]{6}|&[0-9a-f])&l($labels) &8»"
$n = 0
foreach ($r in $Root) {
  $files = if (Test-Path $r -PathType Leaf) { Get-Item $r } else { Get-ChildItem $r -Recurse -File -Include $Include }
  foreach ($f in $files) {
    $t = [IO.File]::ReadAllText($f.FullName, [Text.Encoding]::UTF8)
    $new = [regex]::Replace($t, $rx, { param($m) "&#$($colour[$m.Groups[1].Value])&l$($m.Groups[1].Value) &8»" })
    if ($new -ne $t) {
      $bom = $f.Extension -eq '.ps1'
      [IO.File]::WriteAllText($f.FullName, $new, (New-Object Text.UTF8Encoding $bom)); $n++
    }
  }
}
"$n file(s) recoloured"
