"""Orchestrator loop that delegates via tool `Task` → billing-triage subagent.

  py -3 agents/runtime/demo_subagent_loop.py

Lead tools: Task only (coordinator).
Subagent role: billing-triage → allowedTools=[lookup_order].
"""

from __future__ import annotations

import json
import sys
from pathlib import Path
from typing import Any

_ROOT = Path(__file__).resolve().parents[2]
if str(_ROOT) not in sys.path:
    sys.path.insert(0, str(_ROOT))

from agents.runtime.executors import EXECUTORS  # noqa: E402
from agents.runtime.hooks import post_tool_use  # noqa: E402
from agents.tools.research_allowed import COORDINATOR_ALLOWED  # noqa: E402
from agents.tools.research_tools import RESEARCH_TOOLS  # noqa: E402

CASE_FACTS = """CASE FACTS (do not summarize):
- customer_id: CUS-48219
- order_id: ORD-88421
- requested_refund: 129.00
- currency: USD
"""


def coordinator_tools() -> list[dict[str, Any]]:
    return [t for t in RESEARCH_TOOLS if t["name"] in COORDINATOR_ALLOWED]


class MockResponse:
    def __init__(self, stop_reason: str, content: list[dict[str, Any]]):
        self.stop_reason = stop_reason
        self.content = content


def mock_coordinator(messages: list[dict[str, Any]], turn: int) -> MockResponse:
    """Turn 0: spawn billing-triage. Turn 1: end_turn with summary."""
    if turn == 0:
        return MockResponse(
            "tool_use",
            [
                {
                    "type": "tool_use",
                    "id": "toolu_task_billing",
                    "name": "Task",
                    "input": {
                        "description": "billing-triage",
                        # Shape from skill subagent-brief (Claude Code twin)
                        "prompt": (
                            "ROLE: billing-triage\n"
                            "OWNERSHIP: você é o ÚNICO agent neste run responsável por order_id=ORD-88421.\n"
                            "DO NOT spawn other agents. DO NOT re-triage the same order.\n"
                            "\n"
                            "GOAL (1 outcome):\n"
                            "  Read-only eligibility check for refund request on ORD-88421.\n"
                            "\n"
                            "IN SCOPE:\n"
                            "  - lookup_order(ORD-88421)\n"
                            "  - report: status, line totals, currency, hitl_required (amount > 100 USD)\n"
                            "\n"
                            "OUT OF SCOPE (other agents / lead own these — do not touch):\n"
                            "  - process_refund / payment mutation\n"
                            "  - policy/legal interpretation\n"
                            "  - web research / competitor pricing\n"
                            "  - asking the user clarifying questions\n"
                            "  - re-checking CASE FACTS already listed below\n"
                            "\n"
                            "CASE FACTS (authoritative — do not invent):\n"
                            "  - customer_id: CUS-48219\n"
                            "  - order_id: ORD-88421\n"
                            "  - requested_refund: 129.00 USD\n"
                            "\n"
                            "DONE WHEN:\n"
                            "  ≤10 lines back to lead with fields:\n"
                            "  order_id | status | amount | currency | hitl_required | next_owner=lead\n"
                            "\n"
                            "ANTI-OVERLAP:\n"
                            "  If work looks like web_search or synthesis, STOP and return\n"
                            '  "out_of_scope → escalate_to_lead" — do not broaden brief.'
                        ),
                        "case_facts": CASE_FACTS,
                    },
                }
            ],
        )
    # after tool_result
    last = messages[-1]["content"]
    summary = ""
    if isinstance(last, list) and last:
        try:
            summary = json.loads(last[0].get("content") or "{}").get("summary", "")
        except json.JSONDecodeError:
            summary = str(last)
    return MockResponse(
        "end_turn",
        [
            {
                "type": "text",
                "text": (
                    f"Subagent billing-triage done. {summary} "
                    "Lead will escalate — will not call process_refund here."
                ),
            }
        ],
    )


def run_orchestrator(*, max_turns: int = 6) -> str:
    tools = coordinator_tools()
    print(f"orchestrator tools={[t['name'] for t in tools]}")

    messages: list[dict[str, Any]] = [
        {"role": "user", "content": CASE_FACTS},
        {
            "role": "user",
            "content": "Order ORD-88421 Wireless Hub arrived broken — refund $129?",
        },
    ]

    for turn in range(max_turns):
        resp = mock_coordinator(messages, turn)
        print(f"\n=== turn {turn} stop_reason={resp.stop_reason} ===")

        if resp.stop_reason == "end_turn":
            text = resp.content[0]["text"]
            print(f"final: {text}")
            return text

        if resp.stop_reason != "tool_use":
            return f"[unexpected {resp.stop_reason}]"

        # append assistant tool_use (protocol)
        messages.append({"role": "assistant", "content": resp.content})

        results = []
        for block in resp.content:
            if block.get("type") != "tool_use":
                continue
            name = block["name"]
            print(f"  lead tool_use → {name} (spawn subagent)")
            raw = EXECUTORS[name](block["input"])
            normalized = post_tool_use(name, raw)
            print(f"  [PostToolUse] summary={normalized.get('summary', '')[:80]}...")
            results.append(
                {
                    "type": "tool_result",
                    "tool_use_id": block["id"],
                    "content": json.dumps(normalized, ensure_ascii=False),
                }
            )

        messages.append({"role": "user", "content": results})

    return "[safety cap] max_turns"


if __name__ == "__main__":
    run_orchestrator()
