# Registra subida dos composes no login (sem admin): Startup folder, janela oculta.
# Alternativa admin: -UseScheduledTask
# Uso: powershell -ExecutionPolicy Bypass -File ops/host/compose/register-docker-boot.ps1
param([switch]$UseScheduledTask)

$ErrorActionPreference = "Stop"
$lab11 = Split-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) -Parent
$script = Join-Path $PSScriptRoot "infra-up-all.ps1"

function Write-HiddenStartupLauncher {
  param(
    [Parameter(Mandatory)][string]$Name,
    [Parameter(Mandatory)][string]$PowerShellCommand
  )
  $startup = [Environment]::GetFolderPath("Startup")
  $vbsPath = Join-Path $startup "$Name.vbs"
  $cmdPath = Join-Path $startup "$Name.cmd"
  # Remove old visible .cmd if present
  if (Test-Path $cmdPath) { Remove-Item $cmdPath -Force }

  $escaped = $PowerShellCommand.Replace('\', '\\').Replace('"', '\"')
  $vbs = @"
' Auto-generated — hidden lab boot (WindowStyle 0)
Set sh = CreateObject("WScript.Shell")
sh.Run "powershell.exe -NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -Command ""$escaped""", 0, False
"@
  Set-Content -Path $vbsPath -Value $vbs -Encoding ASCII
  Write-Host "Hidden Startup launcher: $vbsPath"
}

if ($UseScheduledTask) {
  $taskName = "LabEcommerceInfraUp"
  $action = New-ScheduledTaskAction `
    -Execute "powershell.exe" `
    -Argument "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$script`"" `
    -WorkingDirectory $lab11
  $trigger = New-ScheduledTaskTrigger -AtLogOn
  $settings = New-ScheduledTaskSettingsSet `
    -AllowStartIfOnBatteries `
    -DontStopIfGoingOnBatteries `
    -StartWhenAvailable `
    -Hidden `
    -ExecutionTimeLimit (New-TimeSpan -Minutes 15)
  Register-ScheduledTask `
    -TaskName $taskName `
    -Action $action `
    -Trigger $trigger `
    -Settings $settings `
    -Description "Sobe Postgres/Kafka lab 11 + EverShop PG lab 12 após login (hidden)" `
    -Force | Out-Null
  Write-Host "Scheduled task '$taskName' registered (AtLogOn, Hidden)."
} else {
  Write-HiddenStartupLauncher -Name "LabEcommerceInfraUp" -PowerShellCommand `
    "Start-Sleep -Seconds 45; & '$script'"
}

Write-Host "Also enable: Docker Desktop → Settings → General → Start Docker Desktop when you log in"
