# Cross-instance session + preview cache: login/preview on A, save/logout on B.
# Prerequisite: start test Redis via scripts/start-redis-e2e.ps1 (127.0.0.1:6380); set REDIS_PORT=6380 if needed.
# Start each Spring instance with SPRING_PROFILES_ACTIVE=redis,redis-e2e so /api/dev/emotion-inference-call-count is available.
param(
  [string]$BaseA = 'http://localhost:8081',
  [string]$BaseB = 'http://localhost:8082',
  [string]$LoginId = 'redis_sess_e2e',
  [string]$Password = 'password12'
)

$ErrorActionPreference = 'Stop'
$virtualBody = 'redis-session-share-' + [Guid]::NewGuid().ToString('N')

function Get-Csrf($base, $session) {
  return Invoke-RestMethod -Uri "$base/api/auth/csrf" -WebSession $session
}

$s = New-Object Microsoft.PowerShell.Commands.WebRequestSession

function Invoke-DevReset($base) {
  $csrf = Get-Csrf $base $s
  $hdr = @{ $csrf.headerName = $csrf.token }
  Invoke-RestMethod -Method Post -Uri "$base/api/dev/emotion-inference-call-count/reset" -WebSession $s -Headers $hdr | Out-Null
}

Invoke-DevReset $BaseA
Invoke-DevReset $BaseB
$countAStart = Invoke-RestMethod -Uri "$BaseA/api/dev/emotion-inference-call-count" -WebSession $s
$countBStart = Invoke-RestMethod -Uri "$BaseB/api/dev/emotion-inference-call-count" -WebSession $s
Write-Host "counterA_start=$countAStart counterB_start=$countBStart"

$csrf = Get-Csrf $BaseA $s
$h = @{ $csrf.headerName = $csrf.token; 'Content-Type' = 'application/json' }
try {
  Invoke-RestMethod -Uri "$BaseA/api/auth/login" -Method Post -WebSession $s -Headers $h -Body (@{
      loginId  = $LoginId
      password = $Password
    } | ConvertTo-Json) | Out-Null
} catch {
  Invoke-RestMethod -Uri "$BaseA/api/auth/signup" -Method Post -WebSession $s -Headers $h -Body (@{
      loginId  = $LoginId
      password = $Password
      nickname = 'redisE2E'
    } | ConvertTo-Json) | Out-Null
  $csrf = Get-Csrf $BaseA $s
  $h = @{ $csrf.headerName = $csrf.token; 'Content-Type' = 'application/json' }
  Invoke-RestMethod -Uri "$BaseA/api/auth/login" -Method Post -WebSession $s -Headers $h -Body (@{
      loginId  = $LoginId
      password = $Password
    } | ConvertTo-Json) | Out-Null
}

$meA = Invoke-WebRequest -Uri "$BaseA/api/auth/me" -WebSession $s -UseBasicParsing
Write-Host "A me after login: $($meA.StatusCode)"

$preview = Invoke-RestMethod -Uri "$BaseA/api/emotions/analyze" -Method Post -WebSession $s -ContentType 'application/json' -Body (@{ content = $virtualBody } | ConvertTo-Json)
Write-Host "preview_emotion=$($preview.emotion)"

$csrfB = Get-Csrf $BaseB $s
$hB = @{ $csrfB.headerName = $csrfB.token; 'Content-Type' = 'application/json' }
$diary = Invoke-RestMethod -Uri "$BaseB/api/diaries" -Method Post -WebSession $s -Headers $hB -Body (@{ content = $virtualBody } | ConvertTo-Json)
Write-Host "B diary create emotion=$($diary.emotion) id=$($diary.id)"

$countAEnd = Invoke-RestMethod -Uri "$BaseA/api/dev/emotion-inference-call-count" -WebSession $s
$countBEnd = Invoke-RestMethod -Uri "$BaseB/api/dev/emotion-inference-call-count" -WebSession $s
$deltaA = $countAEnd - $countAStart
$deltaB = $countBEnd - $countBStart
Write-Host "counterA_end=$countAEnd counterB_end=$countBEnd deltaA=$deltaA deltaB=$deltaB total=$(( $deltaA + $deltaB ))"
Write-Host "emotion_match=$($diary.emotion -eq $preview.emotion)"

$meBeforeLogout = Invoke-WebRequest -Uri "$BaseA/api/auth/me" -WebSession $s -UseBasicParsing
Write-Host "A me before B logout: $($meBeforeLogout.StatusCode)"

$csrfB = Get-Csrf $BaseB $s
$hB = @{ $csrfB.headerName = $csrfB.token }
Invoke-RestMethod -Uri "$BaseB/api/auth/logout" -Method Post -WebSession $s -Headers $hB | Out-Null

try {
  Invoke-WebRequest -Uri "$BaseA/api/auth/me" -WebSession $s -UseBasicParsing | Out-Null
  Write-Host "A me after B logout: unexpected 200"
} catch {
  $code = $_.Exception.Response.StatusCode.value__
  Write-Host "A me after B logout: $code"
}