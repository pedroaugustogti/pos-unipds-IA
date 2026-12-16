# Cloudflared tunnel (background). Called by Startup VBS.
$ErrorActionPreference = "Stop"
Start-Sleep -Seconds 60
$tokenFile = Join-Path $env:USERPROFILE ".cloudflared\lab-evershop-prod.token"
$token = (Get-Content -LiteralPath $tokenFile -Raw).Trim()
if (-not $token) { throw "empty tunnel token: $tokenFile" }
& cloudflared tunnel run --token $token
