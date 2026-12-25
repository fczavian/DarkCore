# Run while the server is stopped: adds (or replaces) HOLO-CRATE-<NAME> holograms above the five crates
# at the crates warp. Nothing else in holograms.yml changes.
param([string]$Holo = 'C:\SERVER\plugins\FancyHolograms\holograms.yml')
$u = New-Object Text.UTF8Encoding $false
$L = [Collections.Generic.List[string]][IO.File]::ReadAllLines($Holo, [Text.Encoding]::UTF8)
# key, title, tier, colour, x, z (block at y 62)
$crates = @(
  @('spawner', 'SPAWNER CRATE', 'ᴍᴏʙ ѕᴘᴀᴡɴᴇʀѕ',   'ECFB1D', -10, 55),
  @('nova',    'NOVA CRATE',    'ᴅɪᴀᴍᴏɴᴅ ᴛɪᴇʀ',   '0FF3FF',  -5, 56),
  @('dark',    'DARK CRATE',    'ʟᴇɢᴇɴᴅᴀʀʏ ᴛɪᴇʀ', 'FB0606',   0, 57),
  @('rift',    'RIFT CRATE',    'ᴘʀᴇᴍɪᴜᴍ ᴛɪᴇʀ',   'B78AFF',   5, 56),
  @('vote',    'VOTE CRATE',    'ᴠᴏᴛɪɴɢ ʀᴇᴡᴀʀᴅѕ', '55FF00',  10, 55))
foreach ($c in $crates) {
  $name = 'HOLO-CRATE-' + $c[0].ToUpper()
  $s = $L.IndexOf("  ${name}:")
  if ($s -ge 0) { $e = $s + 1; while ($e -lt $L.Count -and $L[$e] -notmatch '^  [^ ].*:\s*$') { $e++ }; $L.RemoveRange($s, $e - $s) }
  $col = '&#' + $c[3]
  $L.AddRange([string[]]@(
    "  ${name}:", '    type: TEXT', '    location:', '      world: spawn',
    ('      x: {0}' -f ($c[4] + 0.5)), '      y: 63.4', ('      z: {0}' -f ($c[5] + 0.5)), '      yaw: 0.0', '      pitch: 0.0',
    '    visibility_distance: 64', '    visibility: ALL', '    persistent: true', '    billboard: center',
    '    scale_x: 1.0', '    scale_y: 1.0', '    scale_z: 1.0', '    shadow_radius: 0.0', '    shadow_strength: 1.0', '    text:',
    "    - '$col&l$($c[1])'",
    "    - '&7$($c[2])'",
    "    - '&r'",
    "    - '&fYour keys: $col%darkcore_crate_key_$($c[0])%'",
    "    - '$col▶ &fRight-click to open'",
    "    - '$col▶ &fLeft-click to preview'",
    '    text_shadow: true', '    see_through: false', '    text_alignment: center', '    update_text_interval: 1000', '    background: transparent'))
}
[IO.File]::WriteAllText($Holo, ($L -join "`n") + "`n", $u)
"crate holograms added"
