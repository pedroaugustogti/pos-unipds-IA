# Registra subida dos composes no login (sem admin): Startup folder.
# Alternativa admin: -UseScheduledTask
# Uso: powershell -ExecutionPolicy Bypass -File scripts/register-docker-boot.ps1
param([switch]$UseScheduledTask)

$ErrorActionPreference = "Stop"
$lab11 = Split-Path $PSScriptRoot -Parent
$script = Join-Path $PSScriptRoot "infra-up-all.ps1"

if ($UseScheduledTask) {
  $taskName = "LabEcommerceInfraUp"
  $action = New-ScheduledTaskAction `
    -Execute "powershell.exe" `
    -Argument "-NoProfile -ExecutionPolicy Bypass -File `"$script`"" `
    -WorkingDirectory $lab11
  $trigger = New-ScheduledTaskTrigger -AtLogOn
  $settings = New-ScheduledTaskSettingsSet `
    -AllowStartIfOnBatteries `
    -DontStopIfGoingOnBatteries `
    -StartWhenAvailable `
    -ExecutionTimeLimit (New-TimeSpan -Minutes 15)
  Register-ScheduledTask `
    -TaskName $taskName `
    -Action $action `
    -Trigger $trigger `
    -Settings $settings `
    -Description "Sobe Postgres/Kafka lab 11 + EverShop PG lab 12 após login" `
    -Force | Out-Null
  Write-Host "Scheduled task '$taskName' registered (AtLogOn)."
} else {
  $startup = [Environment]::GetFolderPath("Startup")
  $cmdPath = Join-Path $startup "LabEcommerceInfraUp.cmd"
  $content = @"
@echo off
rem Delay: Docker Desktop ainda subindo
timeout /t 45 /nobreak >nul
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "$script"
"@
  Set-Content -Path $cmdPath -Value $content -Encoding ASCII
  Write-Host "Startup launcher written: $cmdPath"
}

Write-Host "Also enable: Docker Desktop → Settings → General → Start Docker Desktop when you log in"
