# Run while the server is stopped: removes the named NPCs and their NPC-<name> label holograms. Nothing else changes.
param([string[]]$Names, [string]$NpcFile = 'C:\SERVER\plugins\FancyNpcs\npcs.yml', [string]$Holo = 'C:\SERVER\plugins\FancyHolograms\holograms.yml')
$u = New-Object Text.UTF8Encoding $false
function Remove-Blocks($file, $keyRx, [scriptblock]$isTarget) {
  $L = [IO.File]::ReadAllLines($file, [Text.Encoding]::UTF8); $out = [Collections.Generic.List[string]]::new(); $blk = $null
  $flush = { if ($null -ne $blk) { if (-not (& $isTarget $blk)) { $out.AddRange([string[]]$blk) } } }
  foreach ($l in $L) { if ($l -match $keyRx) { & $flush; $blk = [Collections.Generic.List[string]]::new() }; if ($null -ne $blk) { $blk.Add($l) } else { $out.Add($l) } }
  & $flush
  [IO.File]::WriteAllText($file, ($out -join "`n") + "`n", $u)
}
Remove-Blocks $NpcFile '^  [0-9a-f-]{36}:\s*$' { param($b) $Names | Where-Object { $b -contains "    name: $_" } }
Remove-Blocks $Holo '^  [^ ].*:\s*$' { param($b) $Names | Where-Object { $b[0] -eq "  NPC-${_}:" } }
"removed: $($Names -join ', ')"
