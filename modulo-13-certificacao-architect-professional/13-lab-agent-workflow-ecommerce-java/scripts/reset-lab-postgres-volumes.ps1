# Recria volumes Postgres inbox (lab 11) + EverShop (lab 12) com senhas dev padrão.
$ErrorActionPreference = 'Stop'
$ReactorRoot = Split-Path -Parent $PSScriptRoot
$Lab11 = Join-Path $ReactorRoot '..\11-lab-agent-workflow-ecommerce'
$Lab12 = Join-Path $ReactorRoot '..\12-lab-ecommerce-evershop'
$DefaultsFile = Join-Path $Lab11 'config\lab-dev-defaults.env'

function Read-DotEnv([string]$path) {
  $map = @{}
  if (-not (Test-Path $path)) { return $map }
  Get-Content $path | ForEach-Object {
    $line = $_.Trim()
    if ($line -eq '' -or $line.StartsWith('#')) { return }
    $i = $line.IndexOf('=')
    if ($i -lt 1) { return }
    $map[$line.Substring(0, $i).Trim()] = $line.Substring($i + 1).Trim()
  }
  return $map
}

function Set-EnvKey([hashtable]$map, [string]$key, [string]$value) {
  $map[$key] = $value
}

function Write-DotEnv([string]$path, [hashtable]$map, [string[]]$keyOrder) {
  $lines = New-Object System.Collections.Generic.List[string]
  foreach ($k in $keyOrder) {
    if ($map.ContainsKey($k)) { $lines.Add("$k=$($map[$k])") }
  }
  foreach ($k in ($map.Keys | Sort-Object)) {
    if ($keyOrder -contains $k) { continue }
    $lines.Add("$k=$($map[$k])")
  }
  Set-Content -Path $path -Value $lines -Encoding UTF8
}

$defaults = Read-DotEnv $DefaultsFile
$inboxPwd = $defaults['INBOX_POSTGRES_PASSWORD']
$shopPwd = $defaults['EVERSHOP_POSTGRES_PASSWORD']
if (-not $inboxPwd) { throw "INBOX_POSTGRES_PASSWORD missing in $DefaultsFile" }
if (-not $shopPwd) { throw "EVERSHOP_POSTGRES_PASSWORD missing in $DefaultsFile" }

# lab 11 .env
$env11Path = Join-Path $Lab11 '.env'
$env11 = Read-DotEnv $env11Path
Set-EnvKey $env11 'INBOX_POSTGRES_PASSWORD' $inboxPwd
Set-EnvKey $env11 'EVERSHOP_POSTGRES_PASSWORD' $shopPwd
if (-not $env11['POSTGRES_USER']) { Set-EnvKey $env11 'POSTGRES_USER' 'lab' }
if (-not $env11['POSTGRES_PORT']) { Set-EnvKey $env11 'POSTGRES_PORT' '5440' }
if (-not $env11['POSTGRES_DB']) { Set-EnvKey $env11 'POSTGRES_DB' 'ecommerce_inbox' }
if (-not $env11['KAFKA_PORT']) { Set-EnvKey $env11 'KAFKA_PORT' '9094' }
Write-DotEnv $env11Path $env11 @(
  'ANTHROPIC_API_KEY', 'CLOUDFLARE_API_TOKEN',
  'POSTGRES_USER', 'POSTGRES_PORT', 'KAFKA_PORT', 'POSTGRES_DB',
  'INBOX_POSTGRES_PASSWORD', 'EVERSHOP_POSTGRES_PASSWORD'
)
Write-Host "OK: $env11Path (INBOX + EVERSHOP dev passwords)"

# lab 12 .env + store/.env DB_PASSWORD
$env12Path = Join-Path $Lab12 '.env'
$env12 = Read-DotEnv $env12Path
Set-EnvKey $env12 'POSTGRES_PASSWORD' $shopPwd
if (-not $env12['POSTGRES_USER']) { Set-EnvKey $env12 'POSTGRES_USER' 'evershop' }
if (-not $env12['POSTGRES_PORT']) { Set-EnvKey $env12 'POSTGRES_PORT' '5441' }
if (-not $env12['POSTGRES_DB']) { Set-EnvKey $env12 'POSTGRES_DB' 'evershop' }
Write-DotEnv $env12Path $env12 @('POSTGRES_PORT', 'POSTGRES_USER', 'POSTGRES_PASSWORD', 'POSTGRES_DB')

$storeEnv = Join-Path $Lab12 'store\.env'
if (Test-Path $storeEnv) {
  $content = Get-Content $storeEnv -Raw
  if ($content -match '(?m)^DB_PASSWORD=.*$') {
    $content = $content -replace '(?m)^DB_PASSWORD=.*$', "DB_PASSWORD=`"$shopPwd`""
  } else {
    $content += "`nDB_PASSWORD=`"$shopPwd`"`n"
  }
  Set-Content -Path $storeEnv -Value $content.TrimEnd() -Encoding UTF8 -NoNewline
  Add-Content -Path $storeEnv -Value "`n"
  Write-Host "OK: $storeEnv (DB_PASSWORD)"
}

& (Join-Path $PSScriptRoot 'sync-local-secrets-from-env.ps1')

Push-Location $Lab11
docker compose down -v
docker compose up -d
Pop-Location

Push-Location $Lab12
docker compose down -v
docker compose up -d
Pop-Location

Write-Host 'Postgres volumes recriados (5440 inbox, 5441 evershop).'