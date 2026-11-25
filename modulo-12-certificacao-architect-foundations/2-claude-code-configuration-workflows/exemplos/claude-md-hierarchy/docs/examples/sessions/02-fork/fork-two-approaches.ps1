# CCAR-F 1.7 — two forks from one parent session
$ErrorActionPreference = "Stop"
$parent = if ($args[0]) { $args[0] } else { "billing-race-analysis" }
$root = $PSScriptRoot

Write-Host "Fork A (mutex) from $parent"
claude -p --resume $parent --fork-session "$(Get-Content -Raw (Join-Path $root 'approach-a.md'))"

Write-Host "Fork B (queue) from $parent"
claude -p --resume $parent --fork-session "$(Get-Content -Raw (Join-Path $root 'approach-b.md'))"

Write-Host "Parent session $parent unchanged; each -p used --fork-session (no shared transcript write)."
