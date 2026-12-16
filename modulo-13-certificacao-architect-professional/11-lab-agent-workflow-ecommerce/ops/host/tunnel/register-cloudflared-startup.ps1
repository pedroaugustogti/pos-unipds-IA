# Registra cloudflared no Startup com janela oculta (sem Admin).
# Uso: powershell -ExecutionPolicy Bypass -File ops/host/tunnel/register-cloudflared-startup.ps1
$ErrorActionPreference = "Stop"

$runner = Join-Path $PSScriptRoot "run-cloudflared-tunnel.ps1"
$tokenFile = Join-Path $env:USERPROFILE ".cloudflared\lab-evershop-prod.token"
if (-not (Test-Path $tokenFile)) {
  throw "Token missing: $tokenFile — run setup-cloudflared-tunnel.ps1 first"
}

$startup = [Environment]::GetFolderPath("Startup")
$vbsPath = Join-Path $startup "LabEcommerceCloudflared.vbs"
$cmdPath = Join-Path $startup "LabEcommerceCloudflared.cmd"
if (Test-Path $cmdPath) { Remove-Item $cmdPath -Force }

$escapedRunner = $runner.Replace('\', '\\')
$vbs = @"
' Auto-generated — hidden cloudflared tunnel (WindowStyle 0)
Set sh = CreateObject("WScript.Shell")
sh.Run "powershell.exe -NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File ""$escapedRunner""", 0, False
"@

Set-Content -Path $vbsPath -Value $vbs -Encoding ASCII
Write-Host "Hidden Startup launcher: $vbsPath"
Write-Host "Prefer Admin service when possible: cloudflared service install"
