# Requires logged-in session cookies via API login. Does not print presigned URLs.
param(
  [string]$ApiBase = 'http://localhost:8080',
  [string]$LoginId = 'img_e2e_a_1129',
  [string]$Password = 'password12',
  [string]$Origin = 'http://localhost:5173'
)

$ErrorActionPreference = 'Stop'
$s = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$csrf = Invoke-RestMethod "$ApiBase/api/auth/csrf" -WebSession $s
$h = @{ $csrf.headerName = $csrf.token; 'Content-Type' = 'application/json' }
Invoke-RestMethod "$ApiBase/api/auth/login" -Method Post -WebSession $s -Headers $h -Body (@{
  loginId = $LoginId
  password = $Password
} | ConvertTo-Json) | Out-Null
$csrf2 = Invoke-RestMethod "$ApiBase/api/auth/csrf" -WebSession $s
$h2 = @{ $csrf2.headerName = $csrf2.token; 'Content-Type' = 'application/json' }
$req = Invoke-RestMethod "$ApiBase/api/community/posts/images/upload-requests" -Method Post -WebSession $s -Headers $h2 -Body (@{
  contentType = 'image/png'
  contentLength = 70
} | ConvertTo-Json)

$uploadUrl = $req.uploadUrl
$hostOnly = ([Uri]$uploadUrl).Host
Write-Host "upload-requests: 201 uploadId=$($req.uploadId) s3Host=$hostOnly"

try {
  $opt = Invoke-WebRequest -Uri $uploadUrl -Method Options -Headers @{
    Origin                           = $Origin
    'Access-Control-Request-Method'  = 'PUT'
    'Access-Control-Request-Headers' = 'content-type'
  } -UseBasicParsing
  Write-Host "OPTIONS: $($opt.StatusCode) Access-Control-Allow-Origin=$($opt.Headers['Access-Control-Allow-Origin'])"
} catch {
  $r = $_.Exception.Response
  if ($r) {
    Write-Host "OPTIONS: $([int]$r.StatusCode) (browser PUT will fail before upload)"
  } else {
    Write-Host "OPTIONS: error $($_.Exception.Message)"
  }
}