# Turns menu titles into small text (same letters as small.text-generator.org/minecraft).
# Converts every yml value that starts with "★ " (the GUI title style) and drops the star.
# Placeholders ({page}, %item%, <page_max>) and colour codes are left alone.
# Usage: .\smalltext.ps1 <folder-or-file>          Save as UTF-8 with BOM.
param([Parameter(Mandatory)][string]$Root)
$ErrorActionPreference = 'Stop'
$utf8 = New-Object Text.UTF8Encoding $false
$map = @{
  'a'='ᴀ';'b'='ʙ';'c'='ᴄ';'d'='ᴅ';'e'='ᴇ';'f'='ғ';'g'='ɢ';'h'='ʜ';'i'='ɪ';'j'='ᴊ';'k'='ᴋ';'l'='ʟ';'m'='ᴍ'
  'n'='ɴ';'o'='ᴏ';'p'='ᴘ';'q'='ǫ';'r'='ʀ';'s'='ѕ';'t'='ᴛ';'u'='ᴜ';'v'='ᴠ';'w'='ᴡ';'x'='x';'y'='ʏ';'z'='ᴢ'
}

function ConvertTo-Small([string]$s) {
  # split into protected tokens (placeholders, colour codes) and plain text
  $parts = [regex]::Split($s, '(\{[^}]*\}|%[^%\s]+%|<[^>]+>|&#[0-9A-Fa-f]{6}|&[0-9a-fk-orA-FK-OR])')
  $out = foreach ($p in $parts) {
    if ($p -match '^(\{.*\}|%.*%|<.*>|&.*)$') { $p; continue }
    -join ($p.ToCharArray() | ForEach-Object { $c = [string]$_; $l = $c.ToLowerInvariant(); if ($map.ContainsKey($l)) { $map[$l] } else { $c } })
  }
  -join $out
}

$titleLine = {
  param($m)
  $m.Groups[1].Value + (ConvertTo-Small $m.Groups[3].Value)
}

$changed = 0
Get-ChildItem $Root -Recurse -Filter *.yml | ForEach-Object {
  $orig = [IO.File]::ReadAllText($_.FullName)
  $new = [regex]::Replace($orig, '(?m)^(\s*[\w-]+:\s*([''"]))★ ([^''"\r\n]*)(?=\2)', $titleLine)
  if ($new -ne $orig) { [IO.File]::WriteAllText($_.FullName, $new, $utf8); $changed++ }
}
"$changed file(s) with small-text titles under $Root"
