param(
  [string]$Base = 'http://localhost:8080',
  [string]$LoginId = 'community_list_perf',
  [string]$Password = 'password12',
  [string]$Query = '?page=1&limit=20',
  [int]$Warmup = 5,
  [int]$Iterations = 30
)

$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$csrf = Invoke-RestMethod -Uri "$Base/api/auth/csrf" -WebSession $session
$h = @{ 'Content-Type' = 'application/json'; $csrf.headerName = $csrf.token }
try {
  Invoke-RestMethod -Uri "$Base/api/auth/login" -WebSession $session -Method Post -Headers $h -Body (@{ loginId = $LoginId; password = $Password } | ConvertTo-Json) | Out-Null
} catch {
  Write-Output 'LOGIN_FAIL'
  exit 1
}

$uri = "$Base/api/community/posts$Query"
for ($i = 0; $i -lt $Warmup; $i++) {
  Invoke-WebRequest -Uri $uri -WebSession $session -UseBasicParsing | Out-Null
}

$times = @()
$lastBytes = 0
$lastCount = 0
for ($i = 0; $i -lt $Iterations; $i++) {
  $sw = [System.Diagnostics.Stopwatch]::StartNew()
  $r = Invoke-WebRequest -Uri $uri -WebSession $session -UseBasicParsing
  $sw.Stop()
  $times += $sw.ElapsedMilliseconds
  $lastBytes = [System.Text.Encoding]::UTF8.GetByteCount($r.Content)
  $body = $r.Content | ConvertFrom-Json
  if ($body -is [array]) {
    $lastCount = $body.Count
  } elseif ($null -ne $body.items) {
    $lastCount = @($body.items).Count
  }
}

$sorted = $times | Sort-Object
$mid = [math]::Floor(($sorted.Count - 1) / 2)
$median = if ($sorted.Count % 2 -eq 1) { $sorted[$mid] } else { ($sorted[$mid] + $sorted[$mid + 1]) / 2 }
$p95Idx = [math]::Min([math]::Ceiling(0.95 * $sorted.Count) - 1, $sorted.Count - 1)
$p95 = $sorted[$p95Idx]
Write-Output "COUNT=$lastCount BYTES=$lastBytes MEDIAN_MS=$median P95_MS=$p95"