# Registra boot PM2 oculto (Startup) e remove entrada visível do Registro (pm2-windows-startup).
# Uso: powershell -ExecutionPolicy Bypass -File ops/host/windows/register-pm2-hidden-startup.ps1
$ErrorActionPreference = "Stop"

$bootScript = Join-Path $PSScriptRoot "boot-lab-pm2.ps1"
if (-not (Test-Path $bootScript)) { throw "Missing $bootScript" }

$pm2Startup = Join-Path $env:APPDATA "npm\node_modules\pm2-windows-startup\index.js"
if (Test-Path $pm2Startup) {
  & node $pm2Startup uninstall 2>$null
  Write-Host "Removed HKCU\...\Run PM2 (pm2-windows-startup)"
}

$startup = [Environment]::GetFolderPath("Startup")
$vbsPath = Join-Path $startup "LabEcommercePm2.vbs"
$escaped = $bootScript.Replace('\', '\\')
$vbs = @"
' Auto-generated — hidden PM2 boot (WindowStyle 0)
Set sh = CreateObject("WScript.Shell")
sh.Run "powershell.exe -NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File ""$escaped""", 0, False
"@
Set-Content -Path $vbsPath -Value $vbs -Encoding ASCII
Write-Host "Hidden Startup launcher: $vbsPath"