# Run while the server is stopped. Puts PLAYTIMEREWARDS back from the backup (exactly as it was)
# and gives SETTINGS a fresh id (it had been copied with PLAYTIMEREWARDS' id and replaced him).
$u = New-Object Text.UTF8Encoding $false
$npc = 'C:\SERVER\plugins\FancyNpcs\npcs.yml'
$bak = 'C:\SERVER\Backups\before-rules-settings-npcs-2026-12-22\npcs.yml'
$L = [Collections.Generic.List[string]][IO.File]::ReadAllLines($npc, [Text.Encoding]::UTF8)
for ($i = 1; $i -lt $L.Count; $i++) { if ($L[$i] -eq '    name: SETTINGS' -and $L[$i - 1] -match '^  [0-9a-f-]{36}:\s*$') { $L[$i - 1] = "  $([guid]::NewGuid()):" } }
$B = [IO.File]::ReadAllLines($bak, [Text.Encoding]::UTF8)
$start = -1; for ($i = 1; $i -lt $B.Count; $i++) { if ($B[$i] -eq '    name: PLAYTIMEREWARDS') { $start = $i - 1; break } }
$end = $start + 1; while ($end -lt $B.Count -and $B[$end] -notmatch '^  [0-9a-f-]{36}:\s*$') { $end++ }
if (-not ($L | Where-Object { $_ -eq '    name: PLAYTIMEREWARDS' })) { $L.AddRange([string[]]$B[$start..($end - 1)]) }
[IO.File]::WriteAllText($npc, ($L -join "`n") + "`n", $u)
"restored PLAYTIMEREWARDS ($($end - $start) lines)"
