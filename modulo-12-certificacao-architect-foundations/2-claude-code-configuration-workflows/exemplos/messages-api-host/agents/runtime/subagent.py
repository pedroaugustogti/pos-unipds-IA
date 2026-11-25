"""Spawn a subagent (child loop). Lead calls tool `Task` → host runs this."""

from __future__ import annotations

import json
from pathlib import Path
from typing import Any

from agents.runtime.executors import lookup_order
from agents.tools.research_allowed import spawn_brief
from agents.tools.research_tools import RESEARCH_TOOLS

_ROOT = Path(__file__).resolve().parents[2]


def _load_prompt(path: str | None) -> str:
    if not path:
        return "You are a subagent. Complete the task briefly."
    p = _ROOT / path
    return p.read_text(encoding="utf-8") if p.exists() else path


def _child_tools(allowed: list[str]) -> list[dict[str, Any]]:
    # never inherit Task → no recursive spawn
    return [t for t in RESEARCH_TOOLS if t["name"] in allowed] + [
        t
        for t in [
            {
                "name": "lookup_order",
                "description": "Fetch order by order_id.",
                "input_schema": {
                    "type": "object",
                    "properties": {"order_id": {"type": "string"}},
                    "required": ["order_id"],
                },
            }
        ]
        if "lookup_order" in allowed
    ]


def run_subagent(
    *,
    role: str,
    prompt: str,
    case_facts: str = "",
    max_turns: int = 4,
) -> dict[str, Any]:
    """
    Child agent loop (mock): billing-triage → lookup_order → summary.
    Real deploy: same shape with client.messages.create + stop_reason.
    """
    brief = spawn_brief(role)
    allowed = list(brief.get("allowedTools") or [])
    system = _load_prompt(brief.get("prompt_path"))
    child_tools = _child_tools(allowed)

    print(f"  [subagent] role={role} allowedTools={allowed} tools={[t['name'] for t in child_tools]}")

    # --- mock child turns (didactic; mirrors agent_loop) ---
    if role == "billing-triage" and "lookup_order" in allowed:
        # extract ORD-… from prompt if present
        order_id = "ORD-88421"
        for token in prompt.replace(",", " ").split():
            if token.startswith("ORD-"):
                order_id = token.strip(".")
                break
        raw = lookup_order({"order_id": order_id})
        # PostToolUse-style trim inside child before summary
        raw.pop("_debug_trace", None)
        amount = None
        if raw.get("ok") and raw.get("line_items"):
            # Wireless Hub line used in demo refund ask
            amount = next(
                (i["price"] for i in raw["line_items"] if "Hub" in i.get("name", "")),
                raw.get("total"),
            )
        hitl = amount is not None and float(amount) > 100
        summary = (
            f"order={order_id} status={raw.get('status')} "
            f"item_amount={amount} {raw.get('currency')} "
            f"hitl_required={hitl}. Do not process_refund in this subagent."
        )
        return {
            "ok": True,
            "role": role,
            "allowedTools": allowed,
            "summary": summary,
            "max_turns_budget": max_turns,
            "system_loaded": bool(system),
            "case_facts_injected": bool(case_facts),
        }

    return {
        "ok": False,
        "isError": True,
        "role": role,
        "message": f"no mock path for role={role}",
        "allowedTools": allowed,
    }


def task_tool(inp: dict[str, Any]) -> dict[str, Any]:
    """Executor for tools[] name=Task — spawn subagent."""
    role = str(inp.get("description") or "").strip()
    prompt = str(inp.get("prompt") or "").strip()
    if not role or not prompt:
        return {
            "ok": False,
            "isError": True,
            "category": "validation",
            "message": "Task requires description (role) and prompt",
        }
    return run_subagent(
        role=role,
        prompt=prompt,
        case_facts=str(inp.get("case_facts") or ""),
    )
