"""Support agent tools[] (Messages API). Separate from mcp/ (Claude Code IDE)."""

from __future__ import annotations

from typing import Any

SUPPORT_TOOLS: list[dict[str, Any]] = [
    {
        "name": "lookup_order",
        "description": (
            "Fetch order by order_id for status/delivery. "
            "Do NOT use for refunds — use process_refund."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "order_id": {
                    "type": "string",
                    "description": "Format ORD- followed by digits",
                }
            },
            "required": ["order_id"],
        },
    },
    {
        "name": "process_refund",
        "description": (
            "Start refund after lookup_order. "
            "amount > 100 requires escalate_to_human (HITL)."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "order_id": {"type": "string"},
                "amount": {"type": "number"},
                "currency": {"type": "string", "enum": ["USD", "BRL"]},
            },
            "required": ["order_id", "amount", "currency"],
        },
    },
    {
        "name": "escalate_to_human",
        "description": (
            "HITL when customer asks for human, policy gap, or stuck. "
            "Do not escalate for sentiment or self-reported confidence alone."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "reason": {"type": "string"},
                "case_facts": {"type": "string"},
            },
            "required": ["reason"],
        },
    },
]

DEFAULT_TOOL_CHOICE: dict[str, str] = {"type": "auto"}
