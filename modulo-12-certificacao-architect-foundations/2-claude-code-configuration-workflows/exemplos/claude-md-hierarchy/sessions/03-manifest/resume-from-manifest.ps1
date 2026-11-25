# CCAR-F 5.4 — crash recovery: manifest → session_id → --resume
$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$manifest = Join-Path $root "sample-export\manifest.json"
$facts = Join-Path $root "sample-export\case-facts.md"

$sessionId = py -3 (Join-Path $root "get_session_by_manifest.py") $manifest --print id
Write-Host "Resolved session_id=$sessionId from manifest"

$prompt = @"
$(Get-Content -Raw $facts)

Continue from exported scratchpad. Re-read hot files before any Edit.
"@

claude -p --resume $sessionId $prompt
