# Run only while the server is stopped. Changes just these fields:
#  - KEYMERCHANT NPC: type PLAYER (the wandering trader did not show), glow green
#  - NPC-KEYMERCHANT label: purple #9554FF -> lime #90FB00
# Everything else (positions, skins, other NPCs/holograms) is left as it is.
$u = New-Object Text.UTF8Encoding $false
$npc = 'C:\SERVER\plugins\FancyNpcs\npcs.yml'
$L = [IO.File]::ReadAllLines($npc, [Text.Encoding]::UTF8)
$in = $false; $n = 0
for ($i = 0; $i -lt $L.Count; $i++) {
  if ($L[$i] -match '^  \S') { $in = $false }
  if ($L[$i] -eq '    name: KEYMERCHANT') { $in = $true }
  if ($in) {
    if ($L[$i] -match '^    type: ') { $L[$i] = '    type: PLAYER'; $n++ }
    if ($L[$i] -match '^    glowingColor: ') { $L[$i] = '    glowingColor: green'; $n++ }
  }
}
[IO.File]::WriteAllText($npc, ($L -join "`n") + "`n", $u)
"npc fields changed: $n"

$holo = 'C:\SERVER\plugins\FancyHolograms\holograms.yml'
$H = [IO.File]::ReadAllLines($holo, [Text.Encoding]::UTF8)
$in = $false; $m = 0
for ($i = 0; $i -lt $H.Count; $i++) {
  if ($H[$i] -match '^  \S') { $in = ($H[$i] -eq '  NPC-KEYMERCHANT:') }
  if ($in -and $H[$i] -match '9554FF') { $H[$i] = $H[$i].Replace('9554FF', '90FB00'); $m++ }
}
[IO.File]::WriteAllText($holo, ($H -join "`n") + "`n", $u)
"label lines changed: $m"
