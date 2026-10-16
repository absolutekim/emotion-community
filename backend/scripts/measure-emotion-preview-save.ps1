param(
  [string]$Base = 'http://localhost:8080',
  [string]$LoginId = 'diary_list_verify',
  [string]$Password,
  [int]$Warmup = 3,
  [int]$Iterations = 10
)
if ([string]::IsNullOrWhiteSpace($Password)) {
  $secure = Read-Host -Prompt 'Password' -AsSecureString
  $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
  try { $Password = [Runtime.InteropServices.Marshal]::PtrToStringAuto($ptr) }
  finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}

$virtualBody = "verify-emotion-flow-" + [guid]::NewGuid().ToString('N')

$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$csrf = Invoke-RestMethod -Uri "$Base/api/auth/csrf" -WebSession $session
$h = @{ 'Content-Type' = 'application/json'; $csrf.headerName = $csrf.token }
Invoke-RestMethod -Uri "$Base/api/auth/login" -WebSession $session -Method Post -Headers $h -Body (@{ loginId = $LoginId; password = $Password } | ConvertTo-Json) | Out-Null

for ($w = 0; $w -lt $Warmup; $w++) {
  Invoke-RestMethod -Uri "$Base/api/emotions/analyze" -WebSession $session -Method Post -ContentType 'application/json' -Body (@{ content = $virtualBody } | ConvertTo-Json) | Out-Null
  Invoke-RestMethod -Uri "$Base/api/diaries" -WebSession $session -Method Post -Headers $h -Body (@{ content = $virtualBody } | ConvertTo-Json) | Out-Null
  $virtualBody = "verify-emotion-flow-" + [guid]::NewGuid().ToString('N')
}

$saveTimes = @()
for ($i = 0; $i -lt $Iterations; $i++) {
  $virtualBody = "verify-emotion-flow-" + [guid]::NewGuid().ToString('N')
  Invoke-RestMethod -Uri "$Base/api/emotions/analyze" -WebSession $session -Method Post -ContentType 'application/json' -Body (@{ content = $virtualBody } | ConvertTo-Json) | Out-Null
  $sw = [System.Diagnostics.Stopwatch]::StartNew()
  Invoke-RestMethod -Uri "$Base/api/diaries" -WebSession $session -Method Post -Headers $h -Body (@{ content = $virtualBody } | ConvertTo-Json) | Out-Null
  $sw.Stop()
  $saveTimes += $sw.ElapsedMilliseconds
}

$sorted = $saveTimes | Sort-Object
$mid = [math]::Floor(($sorted.Count - 1) / 2)
$median = if ($sorted.Count % 2 -eq 1) { $sorted[$mid] } else { ($sorted[$mid] + $sorted[$mid + 1]) / 2 }
$p95Idx = [math]::Min([math]::Ceiling(0.95 * $sorted.Count) - 1, $sorted.Count - 1)
$p95 = $sorted[$p95Idx]
Write-Output "SAVE_ONLY_AFTER_PREVIEW_MEDIAN_MS=$median P95_MS=$p95"