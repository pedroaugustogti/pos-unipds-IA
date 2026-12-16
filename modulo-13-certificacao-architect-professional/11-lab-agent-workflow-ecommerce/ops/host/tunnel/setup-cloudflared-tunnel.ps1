# Cria tunnel + DNS loja.guardiaofamilia.com.br → localhost:3001
# Pré: cloudflared instalado; login interativo na 1ª vez.
# Uso: powershell -ExecutionPolicy Bypass -File ops/host/tunnel/setup-cloudflared-tunnel.ps1
$ErrorActionPreference = "Stop"

$tunnelName = "lab-evershop-prod"
$hostname = "loja.guardiaofamilia.com.br"
$cfDir = Join-Path $env:USERPROFILE ".cloudflared"

Write-Host "[tunnel] ensuring login (browser may open)…"
cloudflared tunnel login
if ($LASTEXITCODE -ne 0) { throw "cloudflared tunnel login failed" }

$existing = cloudflared tunnel list 2>$null | Select-String $tunnelName
if (-not $existing) {
  Write-Host "[tunnel] create $tunnelName"
  cloudflared tunnel create $tunnelName
  if ($LASTEXITCODE -ne 0) { throw "tunnel create failed" }
} else {
  Write-Host "[tunnel] already exists: $tunnelName"
}

Write-Host "[tunnel] DNS route $hostname"
cloudflared tunnel route dns $tunnelName $hostname
# ignore if already routed

$list = cloudflared tunnel list
$uuid = ($list | Select-String $tunnelName | ForEach-Object {
  if ($_ -match "([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})") { $Matches[1] }
} | Select-Object -First 1)

if (-not $uuid) { throw "Could not resolve tunnel UUID for $tunnelName" }

New-Item -ItemType Directory -Force -Path $cfDir | Out-Null
$configPath = Join-Path $cfDir "config.yml"
$cred = Join-Path $cfDir "$uuid.json"
@"
tunnel: $uuid
credentials-file: $cred

ingress:
  - hostname: $hostname
    service: http://127.0.0.1:3001
  - service: http_status:404
"@ | Set-Content -Path $configPath -Encoding utf8

Write-Host "[tunnel] config → $configPath"
Write-Host "[tunnel] installing Windows service (may need Admin)…"
try {
  cloudflared service install
  Write-Host "[tunnel] service install OK — start: cloudflared service ou services.msc"
} catch {
  Write-Host "[tunnel] service install failed (run PowerShell as Admin). Meanwhile:"
  Write-Host "  cloudflared tunnel run $tunnelName"
  Write-Host "  # ou token: cloudflared tunnel run --token (Get-Content `$env:USERPROFILE\.cloudflared\lab-evershop-prod.token -Raw)"
  Write-Host "  # Startup sem Admin: LabEcommerceCloudflared.cmd"
}

Write-Host "[tunnel] done. Test: https://$hostname (curl pode ver 403 challenge; browser OK)"
