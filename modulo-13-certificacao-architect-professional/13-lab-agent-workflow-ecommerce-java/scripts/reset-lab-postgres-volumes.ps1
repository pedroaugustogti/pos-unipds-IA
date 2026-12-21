# Recria volumes Postgres inbox + Kafka (infra/docker-compose.yml). EverShop: módulo 12 separado.
$ErrorActionPreference = 'Stop'
$ReactorRoot = Split-Path -Parent $PSScriptRoot
$InfraRoot = Join-Path $ReactorRoot 'infra'
$DefaultsFile = Join-Path $InfraRoot 'lab-dev-defaults.env'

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

$envPath = Join-Path $InfraRoot '.env'
$env = Read-DotEnv $envPath
if (-not (Test-Path $envPath)) {
  Copy-Item (Join-Path $InfraRoot '.env.example') $envPath
  $env = Read-DotEnv $envPath
}
Set-EnvKey $env 'INBOX_POSTGRES_PASSWORD' $inboxPwd
if ($shopPwd) { Set-EnvKey $env 'EVERSHOP_POSTGRES_PASSWORD' $shopPwd }
if (-not $env['POSTGRES_USER']) { Set-EnvKey $env 'POSTGRES_USER' 'lab' }
if (-not $env['POSTGRES_PORT']) { Set-EnvKey $env 'POSTGRES_PORT' '5440' }
if (-not $env['POSTGRES_DB']) { Set-EnvKey $env 'POSTGRES_DB' 'ecommerce_inbox' }
if (-not $env['KAFKA_PORT']) { Set-EnvKey $env 'KAFKA_PORT' '9094' }
Write-DotEnv $envPath $env @(
  'ANTHROPIC_API_KEY', 'CLOUDFLARE_API_TOKEN',
  'POSTGRES_USER', 'POSTGRES_PORT', 'KAFKA_PORT', 'POSTGRES_DB',
  'INBOX_POSTGRES_PASSWORD', 'EVERSHOP_POSTGRES_PASSWORD'
)
Write-Host "OK: $envPath (docker compose)"

$localEnv = Join-Path $ReactorRoot 'local\.env'
if (-not (Test-Path $localEnv)) {
  Copy-Item $envPath $localEnv
  Write-Host "OK: $localEnv (Spring sync)"
}

& (Join-Path $PSScriptRoot 'sync-local-secrets-from-env.ps1')

Push-Location $InfraRoot
docker compose down -v
docker compose up -d
Pop-Location

Write-Host "Inbox+Kafka up. EverShop (:5441): suba o compose do modulo 12 se usar pedidos reais no MCP."