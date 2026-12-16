# Host plane: sobe Docker compose lab 11 (inbox) + lab 12 (EverShop PG).
# Uso: powershell -File ops/host/compose/infra-up-all.ps1
$ErrorActionPreference = "Stop"
$lab11 = Split-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) -Parent
$lab12 = Join-Path (Split-Path $lab11 -Parent) "12-lab-ecommerce-evershop"

Write-Host "[infra] lab 11 → $lab11"
Set-Location $lab11
docker compose up -d
if ($LASTEXITCODE -ne 0) { throw "lab 11 compose failed" }

Write-Host "[infra] lab 12 → $lab12"
Set-Location $lab12
docker compose up -d
if ($LASTEXITCODE -ne 0) { throw "lab 12 compose failed" }

Write-Host "[infra] OK"
docker ps --filter "name=lab-inbox" --filter "name=lab-evershop" --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
