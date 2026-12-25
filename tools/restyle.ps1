# Restyles text to the DarkMC style: one solid red accent, white text, no gradients,
# no small caps, and a single "DARKMC »" prefix.
# Usage: .\restyle.ps1 <folder> [-Java]   (-Java: only edits inside "string literals")
# Save this file as UTF-8 *with* BOM, or Windows PowerShell 5.1 misreads » ▶ and the small caps.
param([Parameter(Mandatory)][string]$Root, [switch]$Java, [switch]$WhiteBase, [switch]$PrefixOnly, [string]$Prefix = '&#E50000&lDARKMC &8» ')
$ErrorActionPreference = 'Stop'
$RED  = '&#E50000'
$utf8 = New-Object Text.UTF8Encoding $false

# Cosmetic menus whose colours ARE the content: only their prefix is changed.
$keepColours = '\\(chatcolor|tag)\\'

$smallCaps = @{
  'ᴀ'='A';'ʙ'='B';'ᴄ'='C';'ᴅ'='D';'ᴇ'='E';'ꜰ'='F';'ɢ'='G';'ʜ'='H';'ɪ'='I';'ᴊ'='J';'ᴋ'='K';'ʟ'='L';'ᴍ'='M'
  'ɴ'='N';'ᴏ'='O';'ᴘ'='P';'ǫ'='Q';'ʀ'='R';'ꜱ'='S';'ᴛ'='T';'ᴜ'='U';'ᴠ'='V';'ᴡ'='W';'ʏ'='Y';'ᴢ'='Z'
}

$capsWord = {
  param($m)
  $w = $m.Value
  foreach ($k in $smallCaps.Keys) { $w = $w.Replace($k, $smallCaps[$k]) }
  $w.ToUpperInvariant()
}

$gradient = {
  param($m)
  $fmt   = ([regex]::Match($m.Value, '^&#[0-9A-Fa-f]{6}((?:&[lnmok])*)')).Groups[1].Value
  $plain = [regex]::Replace($m.Value, '&#[0-9A-Fa-f]{6}(&[lnmok])*', '')
  $RED + $fmt + $plain
}

$hexToRed = {
  param($m)
  $h = [regex]::Match($m.Value, '[0-9A-Fa-f]{6}').Value
  $r = [Convert]::ToInt32($h.Substring(0,2),16); $g = [Convert]::ToInt32($h.Substring(2,2),16); $b = [Convert]::ToInt32($h.Substring(4,2),16)
  $max = [Math]::Max($r,[Math]::Max($g,$b)); $min = [Math]::Min($r,[Math]::Min($g,$b))
  if ($max - $min -le 24) { return $m.Value }   # grey / white: keep
  $m.Value.Replace($h, 'E50000')
}

$colourToken = '&#[0-9A-Fa-f]{6}|&[0-9a-fA-F]|<#[0-9A-Fa-f]{6}>|<(?:green|yellow|gold|aqua|dark_aqua|blue|light_purple|dark_purple|dark_green|red|dark_red|white|gray|dark_gray)>'
$whiteLine = {
  param($m)
  $line = $m.Value
  if ($line -match 'DARKMC') { return $line }
  $first = [regex]::Match($line, $colourToken)
  if (-not $first.Success) { return $line }
  $tok = $first.Value
  if ($tok -match '^(&[4cC7f8F0]|<(red|dark_red|white|gray|dark_gray)>)$') { return $line }
  $h = [regex]::Match($tok, '[0-9A-Fa-f]{6}').Value
  if ($h) {
    $r = [Convert]::ToInt32($h.Substring(0,2),16); $g = [Convert]::ToInt32($h.Substring(2,2),16); $b = [Convert]::ToInt32($h.Substring(4,2),16)
    if ($r -gt 180 -and $g -lt 110 -and $b -lt 110) { return $line }                     # already red
    if ([Math]::Max($r,[Math]::Max($g,$b)) - [Math]::Min($r,[Math]::Min($g,$b)) -le 24) { return $line }  # grey/white
  }
  $white = if ($tok.StartsWith('<')) { '<white>' } else { '&f' }
  $line.Replace($tok, $white)
}

$prefixValue = {
  param($m)
  $q = $m.Groups[2].Value
  $m.Groups[1].Value + $q + $Prefix + $q
}

function Convert-Text([string]$t, [bool]$colours) {
  # 1) module prefixes written inline: "&#FF003E&lCOMBAT &7▶ ", "&aSHOP &8» "
  $t = [regex]::Replace($t, '(&#[0-9A-Fa-f]{6}|&[0-9a-fk-or])+(?:&l)?[A-Z][A-Z +]*?\s*&[78]\s*[▶»]\s?', $Prefix)
  # 2) prefix: values in yml
  $t = [regex]::Replace($t, '(?m)^(\s*[Pp]refix:\s*)([''"]).*?\2[ \t]*$', $prefixValue)
  if (-not $colours) { return $t }
  # 2b) -WhiteBase: a line's first colour becomes white (unless it is already red), so
  #     one-colour messages turn into white text with red highlights.
  if ($WhiteBase) { $t = [regex]::Replace($t, '(?m)^.*$', $whiteLine) }
  # 3) per-letter gradients -> one colour
  $t = [regex]::Replace($t, '(?:&#[0-9A-Fa-f]{6}(?:&[lnmok])*(?:[^&''"\r\n]|&(?![#0-9a-fk-or]))){2,}', $gradient)
  # 4) every other accent colour -> red (greys and white are kept)
  $t = [regex]::Replace($t, '&#[0-9A-Fa-f]{6}', $hexToRed)
  # MiniMessage: gradients, <#hex>, named colours
  $t = [regex]::Replace($t, '<gradient:[^>]*>', '<#E50000>')
  $t = $t.Replace('</gradient>', '')
  $t = [regex]::Replace($t, '<#[0-9A-Fa-f]{6}>', $hexToRed)
  $t = [regex]::Replace($t, '<(green|yellow|gold|aqua|dark_aqua|blue|light_purple|dark_purple|dark_green|red|dark_red)>', '<color:#E50000>')
  $t = [regex]::Replace($t, '</(green|yellow|gold|aqua|dark_aqua|blue|light_purple|dark_purple|dark_green|red|dark_red)>', '</color>')
  $t = [regex]::Replace($t, '&[abcde23569]', $RED, 'IgnoreCase')
  # (small caps are kept: menu titles use them on purpose, see smalltext.ps1)
  # 6) the same colour twice in a row ("&#E50000&lPUFF &#E50000&lGEM")
  $t = [regex]::Replace($t, '(&#E50000)((?:&l)?)([^&''"\r\n]*?)\1\2', '$1$2$3')
  return $t
}

$literal = { param($m) Convert-Text $m.Value $script:colours }
$pattern = if ($Java) { '*.java' } else { '*.yml' }
$changed = 0
Get-ChildItem $Root -Recurse -Filter $pattern | ForEach-Object {
  $orig = [IO.File]::ReadAllText($_.FullName)
  $script:colours = (-not $PrefixOnly) -and ($_.FullName -notmatch $keepColours)
  if ($Java) { $new = [regex]::Replace($orig, '"(?:[^"\\\r\n]|\\.)*"', $literal) }
  else       { $new = Convert-Text $orig $script:colours }
  if ($new -ne $orig) { [IO.File]::WriteAllText($_.FullName, $new, $utf8); $changed++ }
}
"$changed file(s) restyled under $Root"
