# CCAR-F 1.7 — resume named session + delta
$ErrorActionPreference = "Stop"
$session = if ($args[0]) { $args[0] } else { "billing-refund-trace" }
$delta = Join-Path $PSScriptRoot "delta-prompt.md"
$prompt = Get-Content -Raw $delta

Write-Host "Resuming session: $session"
claude -p --resume $session $prompt
