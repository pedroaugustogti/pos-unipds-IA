"""allowedTools per research role (filters; does not define schemas)."""

from __future__ import annotations

# Schemas: research_tools.py — host must register those tools when spawning.

COORDINATOR_ALLOWED: list[str] = ["Task", "AskUser", "AggregateNotes"]
WEB_SEARCH_ALLOWED: list[str] = ["web_search", "fetch_url"]
BILLING_TRIAGE_ALLOWED: list[str] = ["lookup_order"]  # never process_refund / Task
SYNTHESIS_ALLOWED: list[str] = []


def spawn_brief(role: str) -> dict:
    prompts = {
        "web_search": "agents/prompts/web-search.md",
        "synthesis": "agents/prompts/synthesis.md",
        "billing-triage": "agents/prompts/billing-triage.md",
    }
    allowed = {
        "web_search": WEB_SEARCH_ALLOWED,
        "synthesis": SYNTHESIS_ALLOWED,
        "billing-triage": BILLING_TRIAGE_ALLOWED,
        "coordinator": COORDINATOR_ALLOWED,
    }
    return {"prompt_path": prompts.get(role), "allowedTools": allowed.get(role, [])}
