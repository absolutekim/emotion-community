param(
  [string]$Base = 'http://localhost:8080',
  [string]$Username = 'community_verify_a',
  [string]$Password
)
if ([string]::IsNullOrWhiteSpace($Password)) {
  $secure = Read-Host -Prompt 'Password' -AsSecureString
  $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
  try { $Password = [Runtime.InteropServices.Marshal]::PtrToStringAuto($ptr) }
  finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$csrf = Invoke-RestMethod -Uri "$Base/api/auth/csrf" -WebSession $session
$loginBody = @{ loginId = $Username; password = $Password } | ConvertTo-Json
try {
  Invoke-WebRequest -Uri "$Base/api/auth/login" -Method POST -Body $loginBody -ContentType 'application/json' -Headers @{ $csrf.headerName = $csrf.token } -WebSession $session -UseBasicParsing | Out-Null
} catch {
  Write-Output 'LOGIN_FAIL'
  exit 1
}
Invoke-WebRequest -Uri "$Base/api/community/posts" -WebSession $session -UseBasicParsing | Out-Null
$times = @()
for ($i = 0; $i -lt 5; $i++) {
  $sw = [System.Diagnostics.Stopwatch]::StartNew()
  $r = Invoke-WebRequest -Uri "$Base/api/community/posts" -WebSession $session -UseBasicParsing
  $sw.Stop()
  $times += $sw.ElapsedMilliseconds
}
$posts = ($r.Content | ConvertFrom-Json).Count
$sorted = $times | Sort-Object
$mid = $sorted[2]
Write-Output "POST_COUNT=$posts"
Write-Output "TIMES_MS=$($times -join ',')"
Write-Output "MEDIAN_MS=$mid"