# Gera local/application-secrets.yml a partir de local/.env (gitignored)
$ErrorActionPreference = 'Stop'
$ReactorRoot = Split-Path -Parent $PSScriptRoot
$EnvFile = Join-Path $ReactorRoot 'local\.env'
$ExampleFile = Join-Path $ReactorRoot 'local\.env.example'
$OutFile = Join-Path $ReactorRoot 'local\application-secrets.yml'

if (-not (Test-Path $EnvFile)) {
  if (Test-Path $ExampleFile) {
    throw "Crie local/.env (cp local/.env.example local/.env) e preencha ANTHROPIC_API_KEY"
  }
  throw "Arquivo nao encontrado: $EnvFile"
}

function Read-DotEnv([string]$path) {
  $map = @{}
  Get-Content $path | ForEach-Object {
    $line = $_.Trim()
    if ($line -eq '' -or $line.StartsWith('#')) { return }
    $i = $line.IndexOf('=')
    if ($i -lt 1) { return }
    $k = $line.Substring(0, $i).Trim()
    $v = $line.Substring($i + 1).Trim()
    $map[$k] = $v
  }
  return $map
}

$e = Read-DotEnv $EnvFile
$inboxPwd = $e['INBOX_POSTGRES_PASSWORD']
if (-not $inboxPwd) { $inboxPwd = '' }
$evershopPwd = $e['EVERSHOP_POSTGRES_PASSWORD']
$kafkaPort = if ($e['KAFKA_PORT']) { $e['KAFKA_PORT'] } else { '9094' }
$pgPort = if ($e['POSTGRES_PORT']) { $e['POSTGRES_PORT'] } else { '5440' }
$pgUser = if ($e['POSTGRES_USER']) { $e['POSTGRES_USER'] } else { 'lab' }
$pgDb = if ($e['POSTGRES_DB']) { $e['POSTGRES_DB'] } else { 'ecommerce_inbox' }

$yaml = @"
# Gerado por scripts/sync-local-secrets-from-env.ps1 — NAO commitar
# Fonte: local/.env

ANTHROPIC_API_KEY: $($e['ANTHROPIC_API_KEY'])
CLOUDFLARE_API_TOKEN: $($e['CLOUDFLARE_API_TOKEN'])

ACME_APPROVAL_PASSWORD: $($e['ACME_APPROVAL_PASSWORD'])
ACME_APPROVAL_TOKEN_SECRET: $($e['ACME_APPROVAL_TOKEN_SECRET'])
ACME_APPROVAL_PUBLIC_BASE_URL: $($e['ACME_APPROVAL_PUBLIC_BASE_URL'])
ACME_STRIPE_SECRET_KEY: $($e['ACME_STRIPE_SECRET_KEY'])

INBOX_PG_HOST: localhost
INBOX_PG_PORT: $pgPort
INBOX_PG_USER: $pgUser
INBOX_PG_DATABASE: $pgDb
INBOX_POSTGRES_PASSWORD: $inboxPwd
INBOX_PG_PASSWORD: $inboxPwd

OBS_POSTGRES_PASSWORD: $inboxPwd
EVERSHOP_POSTGRES_PASSWORD: $evershopPwd
EVERSHOP_PG_PASSWORD: $evershopPwd

KAFKA_BOOTSTRAP_SERVERS: localhost:$kafkaPort
"@

New-Item -ItemType Directory -Force (Split-Path $OutFile) | Out-Null
Set-Content -Path $OutFile -Value $yaml -Encoding UTF8
Write-Host "OK: $OutFile"