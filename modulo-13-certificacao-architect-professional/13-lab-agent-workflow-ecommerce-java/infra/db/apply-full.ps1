# Recria schema completo (db/init + db/obs) no lab-inbox-postgres — Windows
param(
  [switch]$RecreateVolume,
  [switch]$SkipRoles,
  [switch]$WithSeed
)
$ErrorActionPreference = 'Stop'
$LabRoot = Split-Path -Parent $PSScriptRoot
$DbDir = $PSScriptRoot
$Container = 'lab-inbox-postgres'

function Wait-PostgresHealthy {
  for ($i = 0; $i -lt 60; $i++) {
    $s = docker inspect -f '{{.State.Health.Status}}' $Container 2>$null
    if ($s -eq 'healthy') { return }
    Start-Sleep -Seconds 2
  }
  throw "Postgres nao ficou healthy: $Container"
}

function Invoke-SqlFile([string]$Database, [string]$File) {
  Get-Content -Raw -Encoding UTF8 $File | docker exec -i $Container psql -v ON_ERROR_STOP=1 -q -U lab -d $Database
  if ($LASTEXITCODE -ne 0) { throw "psql falhou: $File -> $Database" }
  Write-Host "OK $(Split-Path $File -Leaf) -> $Database"
}

function Test-TableExists([string]$Database, [string]$Table) {
  $q = "SELECT 1 FROM information_schema.tables WHERE table_schema='public' AND table_name='$Table' LIMIT 1"
  $out = docker exec $Container psql -U lab -d $Database -tAc $q 2>$null
  if (-not $out) { return $false }
  return ($out.ToString().Trim() -eq '1')
}

Push-Location $LabRoot
try {
  if ($RecreateVolume) {
    Write-Host 'Recriando volume Postgres...'
    cmd /c "docker compose stop postgres 2>nul"
    cmd /c "docker compose rm -f postgres 2>nul"
    cmd /c "docker volume rm lab-ecommerce-inbox_lab_pg_data 2>nul"
    cmd /c "docker compose up -d postgres"
    Wait-PostgresHealthy
    Start-Sleep -Seconds 3
  } else {
    cmd /c "docker compose up -d postgres >nul"
    Wait-PostgresHealthy
  }

  Invoke-SqlFile 'postgres' (Join-Path $DbDir 'obs\000_database.sql')

  if (-not (Test-TableExists 'ecommerce_obs' 'process_events')) {
    Invoke-SqlFile 'ecommerce_obs' (Join-Path $DbDir 'obs\001_process_events.sql')
  } else {
    Write-Host 'SKIP obs/001 (process_events ja existe)'
  }

  # Init por tabela (repara DB parcial — ex. emails sem email_replies)
  foreach ($pair in @(
      @{ File = '001_inbox.sql'; IfMissing = 'inbox_messages' },
      @{ File = '002_emails.sql'; IfMissing = 'emails' },
      @{ File = '003_email_replies.sql'; IfMissing = 'email_replies' },
      @{ File = '008_email_send_idempotency.sql'; IfMissing = 'email_send_idempotency' }
    )) {
    $path = Join-Path $DbDir "init\$($pair.File)"
    if ((Test-TableExists 'ecommerce_inbox' $pair.IfMissing)) {
      Write-Host "SKIP $($pair.File)"
    } else {
      Invoke-SqlFile 'ecommerce_inbox' $path
    }
  }
  if (Test-TableExists 'ecommerce_inbox' 'emails') {
    foreach ($f in @(
        '004_emails_queue_columns.sql', '005_emails_retry_count.sql',
        '006_emails_source_kv_id.sql', '007_emails_content_extract.sql', '009_emails_subject_email_from.sql',
        '010_emails_inbound_message_id.sql'
      )) {
      Invoke-SqlFile 'ecommerce_inbox' (Join-Path $DbDir "init\$f")
    }
  }

  if ($WithSeed) {
    $seed = Join-Path $DbDir 'seed\001_harness_acerto_emails.sql'
    if (Test-Path $seed) { Invoke-SqlFile 'ecommerce_inbox' $seed }
  }

  if (-not $SkipRoles) {
    $pwd = $env:CLAUDE_RO_PASSWORD
    if (-not $pwd) {
      Write-Host 'Roles: pulado (use -SkipRoles ou CLAUDE_RO_PASSWORD)'
    } else {
      foreach ($roleFile in @('010_claude_ro.sql', '020_grants_inbox.sql', '021_grants_obs.sql')) {
        $path = Join-Path $DbDir "roles\$roleFile"
        Get-Content -Raw -Encoding UTF8 $path | docker exec -i -e "CLAUDE_RO_PASSWORD=$pwd" $Container `
          psql -v ON_ERROR_STOP=1 -q -v "claude_ro_password=$pwd" -U lab -d postgres
        if ($LASTEXITCODE -ne 0) { throw "roles/$roleFile falhou" }
        Write-Host "OK roles/$roleFile"
      }
    }
  }

  docker exec $Container psql -U lab -d postgres -c '\l' | Select-String 'ecommerce_'
  Write-Host 'Concluido: ecommerce_inbox + ecommerce_obs.'
} finally {
  Pop-Location
}