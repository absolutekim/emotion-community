# Starts test Redis on 127.0.0.1:6380 (system service may still listen on 0.0.0.0:6379).
$ErrorActionPreference = 'Stop'
$redisExe = 'C:\Program Files\Redis\redis-server.exe'
$conf = Join-Path $PSScriptRoot 'redis-e2e.conf'
if (-not (Test-Path $redisExe)) {
  throw "Redis not found at $redisExe"
}
if (-not (Test-Path $conf)) {
  throw "Config not found at $conf"
}
& $redisExe $conf