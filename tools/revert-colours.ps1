# Puts DarkCore's message colours and prefixes back to the original RazeCore ones (backup-before-restyle).
# A line is reverted only when it differs from the backup in colours / prefix arrows alone, so text
# changes made since (renames, new messages, arrows instead of shulkers) are kept.
# Skipped on purpose: essentials\messages.yml (SURVIVAL #0BE1FB) and economy\messages.yml (yellow), both asked for.
param([string[]]$Roots = @('C:\SERVER\DarkCore Source\src\main\resources', 'C:\SERVER\plugins\DarkCore'))
$ErrorActionPreference = 'Stop'
$utf8 = New-Object Text.UTF8Encoding $false
$B = 'C:\SERVER\DarkCore Source\backup-before-restyle\resources'
$skip = @('essentials\messages.yml', 'economy\messages.yml', 'plugin.yml')

function Norm([string]$s) {
  $s = $s -replace '&#[0-9A-Fa-f]{6}', '' -replace '&[0-9A-Fa-fK-Ok-oRr]', '' -replace '[▶»]', ''
  ($s -replace '\s+', ' ').Trim()
}

$total = 0
foreach ($bf in Get-ChildItem $B -Recurse -File -Filter *.yml) {
  $rel = $bf.FullName.Substring($B.Length + 1)
  if ($rel -in $skip) { continue }
  $old = [IO.File]::ReadAllLines($bf.FullName, [Text.Encoding]::UTF8)
  # normalised text -> original line (only when unambiguous)
  $map = @{}; $dup = @{}
  foreach ($l in $old) { $k = Norm $l; if ($map.ContainsKey($k) -and $map[$k] -ne $l) { $dup[$k] = 1 } else { $map[$k] = $l } }
  foreach ($root in $Roots) {
    $f = Join-Path $root $rel
    if (-not (Test-Path -LiteralPath $f)) { continue }
    $cur = [IO.File]::ReadAllLines($f, [Text.Encoding]::UTF8)
    $same = $cur.Count -eq $old.Count
    $n = 0
    for ($i = 0; $i -lt $cur.Count; $i++) {
      $l = $cur[$i]; $k = Norm $l
      $want = $null
      if ($same -and (Norm $old[$i]) -eq $k) { $want = $old[$i] }
      elseif ($map.ContainsKey($k) -and -not $dup.ContainsKey($k)) { $want = $map[$k] }
      if ($null -ne $want -and $want -ne $l) { $cur[$i] = $want; $n++ }
    }
    if ($n) { [IO.File]::WriteAllText($f, ($cur -join "`n") + "`n", $utf8); $total += $n; "{0,4}  {1}" -f $n, $f.Replace('C:\SERVER\', '') }
  }
}
"reverted $total lines"
