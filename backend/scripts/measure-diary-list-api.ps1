param(
  [string]$Base = 'http://localhost:8080',
  [string]$LoginId = 'diary_list_verify',
  [string]$Password,
  [string]$Query = ''
)
if ([string]::IsNullOrWhiteSpace($Password)) {
  $secure = Read-Host -Prompt 'Password' -AsSecureString
  $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
  try { $Password = [Runtime.InteropServices.Marshal]::PtrToStringAuto($ptr) }
  finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}

$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$csrf = Invoke-RestMethod -Uri "$Base/api/auth/csrf" -WebSession $session
$h = @{ 'Content-Type' = 'application/json'; $csrf.headerName = $csrf.token }
Invoke-RestMethod -Uri "$Base/api/auth/login" -WebSession $session -Method Post -Headers $h -Body (@{ loginId = $LoginId; password = $Password } | ConvertTo-Json) | Out-Null

$uri = "$Base/api/diaries$Query"
for ($i = 0; $i -lt 5; $i++) {
  Invoke-WebRequest -Uri $uri -WebSession $session -UseBasicParsing | Out-Null
}
$times = @()
$lastBytes = 0
$lastCount = 0
for ($i = 0; $i -lt 30; $i++) {
  $sw = [System.Diagnostics.Stopwatch]::StartNew()
  $r = Invoke-WebRequest -Uri $uri -WebSession $session -UseBasicParsing
  $sw.Stop()
  $times += $sw.ElapsedMilliseconds
  $lastBytes = $r.RawContentLength
  $body = $r.Content | ConvertFrom-Json
  if ($body -is [array]) { $lastCount = $body.Count }
  elseif ($body.items) { $lastCount = $body.items.Count }
}
$sorted = $times | Sort-Object
$mid = [math]::Floor(($sorted.Count - 1) / 2)
$median = if ($sorted.Count % 2 -eq 1) { $sorted[$mid] } else { ($sorted[$mid] + $sorted[$mid + 1]) / 2 }
$p95Idx = [math]::Min([math]::Ceiling(0.95 * $sorted.Count) - 1, $sorted.Count - 1)
$p95 = $sorted[$p95Idx]
Write-Output "COUNT=$lastCount BYTES=$lastBytes MEDIAN_MS=$median P95_MS=$p95"