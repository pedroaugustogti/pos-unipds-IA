# Host plane: dump Postgres inbox (5434) + EverShop (5435). Senhas via .env.
# Uso: powershell -File ops/host/postgres/backup-pg.ps1
$ErrorActionPreference = "Stop"

$lab11 = Split-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) -Parent
$lab12 = Join-Path (Split-Path $lab11 -Parent) "12-lab-ecommerce-evershop"
$outDir = Join-Path $lab11 "data\backups"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

function Read-DotEnv($path) {
  $map = @{}
  if (-not (Test-Path $path)) { return $map }
  Get-Content $path | ForEach-Object {
    $line = $_.Trim()
    if (-not $line -or $line.StartsWith("#")) { return }
    $i = $line.IndexOf("=")
    if ($i -le 0) { return }
    $k = $line.Substring(0, $i).Trim()
    $v = $line.Substring($i + 1).Trim()
    if (($v.StartsWith('"') -and $v.EndsWith('"')) -or ($v.StartsWith("'") -and $v.EndsWith("'"))) {
      $v = $v.Substring(1, $v.Length - 2)
    }
    $map[$k] = $v
  }
  return $map
}

$env11 = Read-DotEnv (Join-Path $lab11 ".env")
$env12 = Read-DotEnv (Join-Path $lab12 ".env")
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"

$inboxPass = $env11["INBOX_POSTGRES_PASSWORD"]
$shopPass = $env12["POSTGRES_PASSWORD"]
if (-not $shopPass) { $shopPass = $env11["EVERSHOP_POSTGRES_PASSWORD"] }
if (-not $inboxPass) { throw "INBOX_POSTGRES_PASSWORD missing in lab 11 .env" }
if (-not $shopPass) { throw "POSTGRES_PASSWORD / EVERSHOP_POSTGRES_PASSWORD missing" }

$inboxOut = Join-Path $outDir "inbox-$stamp.sql"
$shopOut = Join-Path $outDir "evershop-$stamp.sql"

Write-Host "[backup] inbox → $inboxOut"
$env:PGPASSWORD = $inboxPass
docker exec -e PGPASSWORD=$inboxPass lab-inbox-postgres pg_dump -U lab -d ecommerce_inbox > $inboxOut
if ($LASTEXITCODE -ne 0) { throw "inbox dump failed" }

Write-Host "[backup] evershop → $shopOut"
docker exec -e PGPASSWORD=$shopPass lab-evershop-postgres pg_dump -U evershop -d evershop > $shopOut
if ($LASTEXITCODE -ne 0) { throw "evershop dump failed" }

Get-ChildItem $outDir -Filter "*.sql" |
  Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-14) } |
  Remove-Item -Force

Write-Host "[backup] OK → $outDir"
Get-ChildItem $outDir | Sort-Object LastWriteTime -Descending |
  Select-Object -First 6 Name, Length, LastWriteTime | Format-Table -AutoSize
