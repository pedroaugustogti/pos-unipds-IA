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
3. Build `TriageBrief` — **focus = last reply** (else initial)
4. **Model router** (Agent SDK + MCP `lookup_*` / `verify_payment`) — requires `ANTHROPIC_API_KEY` (`--no-router` to skip)
5. Persist `email_triage_runs` (brief + route/usage) + `process_events`
6. On failure: retry until `kafka.maxRetries`, then `emails.queue.dlq` + `CANCELLED`
