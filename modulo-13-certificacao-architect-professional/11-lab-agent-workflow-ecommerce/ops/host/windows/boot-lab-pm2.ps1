# PM2 lab (inbox + EverShop) no login — sem janela de console.
# Preferir ecosystem (env limpo) em vez de resurrect de dump antigo do Cursor.
$ErrorActionPreference = "Stop"

Start-Sleep -Seconds 90

$lab11 = Split-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) -Parent
$lab12 = Join-Path (Split-Path $lab11 -Parent) "12-lab-ecommerce-evershop\store"

$pm2 = (Get-Command pm2 -ErrorAction Stop).Source
$pm2Dir = Split-Path $pm2 -Parent
$env:Path = "$pm2Dir;$env:Path"

function Wait-Docker {
  $deadline = (Get-Date).AddMinutes(8)
  while ((Get-Date) -lt $deadline) {
    try {
      docker info 2>$null | Out-Null
      if ($LASTEXITCODE -eq 0) { return $true }
    } catch {}
    Start-Sleep -Seconds 5
  }
  return $false
}

if (-not (Wait-Docker)) {
  "[boot-pm2] Docker indisponível após timeout — abortando PM2" | Out-File -Append `
    (Join-Path $lab11 "logs\boot-pm2.log")
  exit 0
}

$log = Join-Path $lab11 "logs\boot-pm2.log"
"[boot-pm2] $(Get-Date -Format o) starting ecosystems" | Out-File -Append $log

pm2 delete all 2>> $log | Out-Null

function Test-LabApiKey($envPath) {
  if (-not (Test-Path $envPath)) { return $false }
  foreach ($line in Get-Content $envPath) {
    $t = $line.Trim()
    if (-not $t -or $t.StartsWith("#")) { continue }
    if ($t -match '^ANTHROPIC_API_KEY=(.+)$') {
      return [bool]$Matches[1].Trim()
    }
  }
  return $false
}

$hasApiKey = Test-LabApiKey (Join-Path $lab11 ".env")

Set-Location $lab11
if ($hasApiKey) {
  pm2 start ecosystem.config.cjs 2>> $log
} else {
  "[boot-pm2] sem ANTHROPIC_API_KEY — só lab-inbox-poll (evita crash loop do consume)" | Out-File -Append $log
  pm2 start ecosystem.config.cjs --only lab-inbox-poll 2>> $log
}
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Set-Location $lab12
pm2 start ecosystem.config.cjs 2>> $log
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

pm2 save 2>> $log
"[boot-pm2] $(Get-Date -Format o) OK" | Out-File -Append $log