# Run while the server is stopped: adds (or replaces) HOLO-FARM above the spawn farm gate. Nothing else changes.
param([string]$Holo = 'C:\SERVER\plugins\FancyHolograms\holograms.yml')
$u = New-Object Text.UTF8Encoding $false
$L = [Collections.Generic.List[string]][IO.File]::ReadAllLines($Holo, [Text.Encoding]::UTF8)
$s = $L.IndexOf('  HOLO-FARM:'); if ($s -ge 0) { $e = $s + 1; while ($e -lt $L.Count -and $L[$e] -notmatch '^  [^ ].*:\s*$') { $e++ }; $L.RemoveRange($s, $e - $s) }
$L.AddRange([string[]]@(
  '  HOLO-FARM:', '    type: TEXT', '    location:', '      world: spawn', '      x: 42.5', '      y: 64.6', '      z: 42.5', '      yaw: 0.0', '      pitch: 0.0',
  '    visibility_distance: 64', '    visibility: ALL', '    persistent: true', '    billboard: center',
  '    scale_x: 1.0', '    scale_y: 1.0', '    scale_z: 1.0', '    shadow_radius: 0.0', '    shadow_strength: 1.0', '    text:',
  "    - '&#90FB00&lFARM'",
  "    - '&fHarvest &#FFDE00wheat&f, &#E3B66Bpotatoes &fand &#90FB00melons'",
  "    - '&fCrops grow back in seconds!'",
  "    - '&r'",
  "    - '&7Sell your crops at &#90FB00/sellgui'",
  '    text_shadow: true', '    see_through: false', '    text_alignment: center', '    update_text_interval: -1', '    background: transparent'))
[IO.File]::WriteAllText($Holo, ($L -join "`n") + "`n", $u)
"HOLO-FARM added"
