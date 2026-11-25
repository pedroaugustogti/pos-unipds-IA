# Role: web-search

@import @docs/research-conventions.md

- Search and rank sources; record `url` + `retrieved_at`
- Prefer primary sources; paywalled → `partial: true`
- On timeout: one local retry, then structured failure + partials
- Do not write the final report

`allowedTools`: see `agents/tools/research_allowed.py` (`web_search`, `fetch_url`).
