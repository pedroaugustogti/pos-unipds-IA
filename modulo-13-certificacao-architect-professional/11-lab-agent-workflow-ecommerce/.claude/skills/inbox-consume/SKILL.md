---
name: inbox-consume
description: >
  Consume emails.queue: load email history, build TriageBrief focused on the
  latest message, start triage. Handles retries and DLQ after maxRetries.
---

# Inbox consume (triage starter)

App: `apps/inbox-pipeline` (use-case `ConsumeAndStartTriage`).

```bash
npm run inbox:consume
```

Per message:
1. Mark `consumed_at` + status `IN_PROCESS`
2. Load `emails` + `email_replies`
3. **Prompt-injection gate** (`prompt_injection_gate`) — scan extract/replies; se block → `CANCELLED` + brief com `guardrail` (sem model router)
4. Build `TriageBrief` — **focus = last reply** (else initial)
5. **Model router** (`config/router.json`: default `haiku` + `--bare`) + MCP — **requires `ANTHROPIC_API_KEY` in `.env`** (bare ignores Cursor/`claude /login`; PM2 carrega via `ecosystem.config.cjs`). Verify: `npm run inbox:auth:verify`. `--no-router` to skip; override `ROUTER_MODEL`
6. Persist `email_triage_runs` (brief + route/usage + guardrail) + `process_events`
7. On failure: retry until `kafka.maxRetries`, then `emails.queue.dlq` + `CANCELLED`
