# Writes the DarkMC leaderboard holograms (FancyHolograms, file format version 2).
# Run ONLY while the server is stopped (FancyHolograms overwrites holograms.yml on shutdown).
# Existing holograms with other names are kept. Usage: .\holograms.ps1 [-Out <path>]
param([string]$Out = 'C:\SERVER\plugins\FancyHolograms\holograms.yml')
$ErrorActionPreference = 'Stop'
$C = '#0BE1FB'

# name, stat id (DarkCore %darkcore_top_<stat>_...%), title, value prefix, own-value placeholder, x
$boards = @(
  @('HOLO-BALANCE',  'money',      'ᴛᴏᴘ ʙᴀʟᴀɴᴄᴇ',      '$', '$%darkcore_balance_short_money%', -12),
  @('HOLO-KILLS',    'kills',      'ᴛᴏᴘ ᴋɪʟʟѕ',        '',  '%darkcore_stat_kills%',          -6),
  @('HOLO-DEATHS',   'deaths',     'ᴛᴏᴘ ᴅᴇᴀᴛʜѕ',       '',  '%darkcore_stat_deaths%',          0),
  @('HOLO-BLOCKS',   'blockmined', 'ᴛᴏᴘ ʙʟᴏᴄᴋѕ ᴍɪɴᴇᴅ', '',  '%darkcore_stat_blockmined%',      6),
  @('HOLO-PLAYTIME', 'playtime',   'ᴛᴏᴘ ᴘʟᴀʏᴛɪᴍᴇ',     '',  '%darkcore_stat_playtime%',       12)
)

function Q([string]$s) { "'" + $s.Replace("'", "''") + "'" }

$y = @()
foreach ($b in $boards) {
  $name, $stat, $title, $pre, $own, $x = $b
  $mode = if ($stat -eq 'playtime') { 'value' } else { 'value_short' }
  $y += "  ${name}:"
  $y += "    type: TEXT"
  $y += "    location:"
  $y += "      world: spawn"
  $y += "      x: $x.5"
  $y += "      y: 63.5"
  $y += "      z: 10.5"
  $y += "      yaw: 180.0"
  $y += "      pitch: 0.0"
  $y += "    visibility_distance: 32"
  $y += "    visibility: ALL"
  $y += "    persistent: true"
  $y += "    billboard: center"
  $y += "    scale_x: 1.0"
  $y += "    scale_y: 1.0"
  $y += "    scale_z: 1.0"
  $y += "    shadow_radius: 0.0"
  $y += "    shadow_strength: 1.0"
  $y += "    text:"
  $y += "    - " + (Q "<$C><b>$title</b>")
  $y += "    - " + (Q "<dark_gray>━━━━━━━━━━━━━━━━")
  for ($i = 1; $i -le 10; $i++) {
    $y += "    - " + (Q "<$C>#$i <white>%darkcore_top_${stat}_name_$i% <dark_gray>» <$C>$pre%darkcore_top_${stat}_${mode}_$i%")
  }
  $y += "    - " + (Q "<dark_gray>━━━━━━━━━━━━━━━━")
  $y += "    - " + (Q "<gray>ʏᴏᴜ <dark_gray>» <white>$own")
  $y += "    text_shadow: true"
  $y += "    see_through: false"
  $y += "    text_alignment: center"
  $y += "    update_text_interval: 10000"
  $y += "    background: transparent"
}

# Keep any other holograms already in the file.
$keep = @()
if (Test-Path $Out) {
  $old = [IO.File]::ReadAllLines($Out, [Text.Encoding]::UTF8)
  $inHolos = $false; $skip = $false
  foreach ($line in $old) {
    if ($line -match '^holograms:') { $inHolos = $true; continue }
    if (-not $inHolos) { continue }
    if ($line -match '^  ([^ ].*):\s*$') { $skip = $boards.ForEach({ $_[0] }) -contains $Matches[1] }
    if ($line -match '^\S') { $inHolos = $false; continue }
    if (-not $skip) { $keep += $line }
  }
}
$all = @('version: 2 # DO NOT CHANGE', 'holograms:') + $keep + $y
[IO.File]::WriteAllText($Out, ($all -join "`n") + "`n", (New-Object Text.UTF8Encoding $false))
"Wrote $($boards.Count) leaderboard holograms (+$(($keep | Where-Object { $_ -match '^  [^ ]' }).Count) kept) to $Out"
