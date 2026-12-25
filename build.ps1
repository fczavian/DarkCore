# Builds DarkCore.jar with the server's bundled JDK, compiling against the server's own
# libraries and plugin jars (no Maven needed). Usage:  .\build.ps1 [-Deploy]
param([switch]$Deploy, [string]$Server = 'C:\SERVER\PLUGIN SOURCE\build-server', [string]$Jdk = 'C:\SERVER\PLUGIN SOURCE\jdk\bin')
$ErrorActionPreference = 'Stop'
$root   = $PSScriptRoot
$server = $Server
$jdk    = $Jdk
$build  = Join-Path $root 'build'
$classes = Join-Path $build 'classes'

if (Test-Path $build) { Remove-Item $build -Recurse -Force }
New-Item -ItemType Directory -Force $classes | Out-Null

$cp = @(Get-ChildItem (Join-Path $server 'libraries') -Recurse -Filter *.jar | ForEach-Object FullName) +
      @(Get-ChildItem (Join-Path $server 'plugins') -Filter *.jar | Where-Object Name -notlike 'DarkCore*' | ForEach-Object FullName)
$cpFile = Join-Path $build 'cp.txt'
('-cp "' + (($cp -join ';').Replace('\','/')) + '"') | Set-Content $cpFile -Encoding ascii

$src = Join-Path $build 'sources.txt'
Get-ChildItem (Join-Path $root 'src\main\java') -Recurse -Filter *.java |
  ForEach-Object { '"' + $_.FullName.Replace('\','/') + '"' } | Set-Content $src -Encoding ascii

$errFile = Join-Path $build 'errors.txt'
$ErrorActionPreference = 'Continue'
& (Join-Path $jdk 'javac.exe') -proc:none -nowarn -encoding UTF-8 --release 25 -Xmaxerrs 1000 -d $classes "@$cpFile" "@$src" 2>&1 |
  ForEach-Object { "$_" } | Out-File $errFile -Encoding utf8
if ($LASTEXITCODE -ne 0) {
  Get-Content $errFile | Select-Object -Last 1
  Write-Host "Compile FAILED - see build\errors.txt"
  exit 1
}

Copy-Item (Join-Path $root 'src\main\resources\*') $classes -Recurse -Force
$jar = Join-Path $build 'DarkCore.jar'
& (Join-Path $jdk 'jar.exe') --create --file $jar -C $classes .
Write-Host ("Built {0} ({1:N0} KB)" -f $jar, ((Get-Item $jar).Length / 1KB))

if ($Deploy) {
  Copy-Item $jar (Join-Path $server 'plugins\DarkCore.jar') -Force
  Write-Host 'Deployed to plugins\DarkCore.jar'
}
