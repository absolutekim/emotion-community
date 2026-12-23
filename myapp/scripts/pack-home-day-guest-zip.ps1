$ErrorActionPreference = 'Stop'
$root = Resolve-Path (Join-Path $PSScriptRoot '..')
$compareDir = Join-Path $root 'e2e-artifacts\home-ui-compare'
$staging = Join-Path $compareDir '_zip-staging'
$zipPath = Join-Path $compareDir 'home-day-guest-compare.zip'

$files = @(
  'before\1280-day-guest.png',
  'before\390-day-guest.png',
  'after\1280-day-guest.png',
  'after\390-day-guest.png'
)

if (Test-Path $staging) { Remove-Item -Recurse -Force $staging }
New-Item -ItemType Directory -Path $staging | Out-Null

foreach ($rel in $files) {
  $src = Join-Path $compareDir $rel
  if (-not (Test-Path $src)) {
    throw "Missing capture: $src"
  }
  $destDir = Join-Path $staging (Split-Path $rel -Parent)
  New-Item -ItemType Directory -Path $destDir -Force | Out-Null
  Copy-Item $src (Join-Path $staging $rel) -Force
}

if (Test-Path $zipPath) { Remove-Item -Force $zipPath }
Compress-Archive -Path (Join-Path $staging '*') -DestinationPath $zipPath -Force
Remove-Item -Recurse -Force $staging
Write-Host "Wrote $zipPath"