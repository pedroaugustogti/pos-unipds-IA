"""Host loop: stop_reason + tools + Pre/PostToolUse + tool_choice.

  py -3 agents/runtime/agent_loop.py
  py -3 agents/runtime/agent_loop.py --live
"""

from __future__ import annotations

import argparse
import json
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Any

# permite rodar da raiz do exemplo: py -3 agents/runtime/agent_loop.py
_ROOT = Path(__file__).resolve().parents[2]
if str(_ROOT) not in sys.path:
    sys.path.insert(0, str(_ROOT))

from agents.policy.roles import tools_for_role  # noqa: E402
from agents.runtime.executors import EXECUTORS  # noqa: E402
from agents.runtime.hooks import pre_tool_use, post_tool_use  # noqa: E402
from agents.runtime.principal import get_principal, use_role  # noqa: E402
from agents.tools.support_tools import SUPPORT_TOOLS  # noqa: E402

CASE_FACTS = """CASE FACTS (do not summarize):
- customer_id: CUS-48219
- order_id: ORD-88421
- requested_refund: 129.00
- currency: USD
- policy_auto_refund_limit: 100.00
- actor_role: support_l2
"""


def tools_for_current_principal() -> list[dict]:
    """Least privilege: só schemas que o role pode ver."""
    allowed = set(tools_for_role(get_principal().role))
    return [t for t in SUPPORT_TOOLS if t["name"] in allowed]


@dataclass
class ToolUse:
    id: str
    name: str
    input: dict[str, Any]


def extract_tool_uses(content: list[Any]) -> list[ToolUse]:
    out: list[ToolUse] = []
    for block in content:
        btype = block["type"] if isinstance(block, dict) else getattr(block, "type", None)
        if btype != "tool_use":
            continue
        if isinstance(block, dict):
            out.append(ToolUse(block["id"], block["name"], dict(block.get("input") or {})))
        else:
            out.append(ToolUse(block.id, block.name, dict(block.input or {})))
    return out


def content_as_dicts(content: list[Any]) -> list[dict[str, Any]]:
    out: list[dict[str, Any]] = []
    for block in content:
        if isinstance(block, dict):
            out.append(block)
            continue
        if block.type == "text":
            out.append({"type": "text", "text": block.text})
        elif block.type == "tool_use":
            out.append(
                {
                    "type": "tool_use",
                    "id": block.id,
                    "name": block.name,
                    "input": block.input,
                }
            )
    return out


def extract_text(content: list[Any]) -> str:
    parts: list[str] = []
    for block in content:
        if isinstance(block, dict) and block.get("type") == "text":
            parts.append(block.get("text") or "")
        elif getattr(block, "type", None) == "text":
            parts.append(block.text)
    return "\n".join(p for p in parts if p).strip()


def run_tools_with_hooks(tool_uses: list[ToolUse]) -> list[dict[str, Any]]:
    """PreToolUse → execute ou redirect → PostToolUse → tool_result."""
    results: list[dict[str, Any]] = []
    for tu in tool_uses:
        decision = pre_tool_use(tu.name, tu.input)
        print(f"  [PreToolUse] {tu.name}: allow={decision.allow} ({decision.reason})")

        name = tu.name
        inp = decision.input

        if not decision.allow and decision.redirect_tool:
            name = decision.redirect_tool
            inp = {
                "reason": decision.reason,
                "case_facts": CASE_FACTS,
            }
            print(f"  [PreToolUse] redirect → {name}")
        elif not decision.allow:
            results.append(
                {
                    "type": "tool_result",
                    "tool_use_id": tu.id,
                    "is_error": True,
                    "content": json.dumps(
                        {
                            "ok": False,
                            "category": "permission",
                            "retryable": False,
                            "message": decision.reason,
                        }
                    ),
                }
            )
            continue

        impl = EXECUTORS.get(name)
        if impl is None:
            raw: dict[str, Any] = {
                "ok": False,
                "isError": True,
                "message": f"unknown tool: {name}",
            }
        else:
            raw = impl(inp)

        normalized = post_tool_use(name, raw)
        print(f"  [PostToolUse] {name}: keys={list(normalized.keys())}")

        results.append(
            {
                "type": "tool_result",
                "tool_use_id": tu.id,
                "content": json.dumps(normalized, ensure_ascii=False),
                "is_error": bool(normalized.get("isError") or normalized.get("ok") is False),
            }
        )
    return results


# --- Mock model: demonstra tool_choice forçada → refund bloqueado → HITL → end_turn ---


class MockResponse:
    def __init__(self, stop_reason: str, content: list[dict[str, Any]]):
        self.stop_reason = stop_reason
        self.content = content


def mock_create(
    messages: list[dict[str, Any]],
    tool_choice: dict[str, Any],
) -> MockResponse:
    n_assistant = sum(1 for m in messages if m["role"] == "assistant")
    choice_type = tool_choice.get("type")

    # Step 1: forced lookup (tool_choice tool)
    if n_assistant == 0 and choice_type == "tool":
        return MockResponse(
            "tool_use",
            [
                {
                    "type": "tool_use",
                    "id": "toolu_lookup",
                    "name": tool_choice.get("name", "lookup_order"),
                    "input": {"order_id": "ORD-88421"},
                }
            ],
        )

    # Step 2: tenta refund $129 (PreToolUse vai redirecionar)
    if n_assistant == 1:
        return MockResponse(
            "tool_use",
            [
                {
                    "type": "tool_use",
                    "id": "toolu_refund",
                    "name": "process_refund",
                    "input": {
                        "order_id": "ORD-88421",
                        "amount": 129.0,
                        "currency": "USD",
                    },
                }
            ],
        )

    # Step 3: mensagem final
    return MockResponse(
        "end_turn",
        [
            {
                "type": "text",
                "text": (
                    "Pedido ORD-88421 entregue. Refund $129 > limite $100 — "
                    "abri HITL-1001. Um humano vai concluir."
                ),
            }
        ],
    )


def api_create(
    client: Any,
    messages: list[dict[str, Any]],
    tool_choice: dict[str, Any],
    tools: list[dict[str, Any]] | None = None,
) -> Any:
    return client.messages.create(
        model="claude-sonnet-4-5-20250929",
        max_tokens=2048,
        system=(
            "You are Acme support. Use tools. "
            "Respect CASE FACTS. Refunds > 100 need human. "
            f"Acting as role={get_principal().role}."
        ),
        tools=tools if tools is not None else tools_for_current_principal(),
        tool_choice=tool_choice,
        messages=messages,
    )


def run_support_loop(
    *,
    live: bool = False,
    max_turns: int = 8,
    role: str = "support_l2",
) -> str:
    """
    tool_choice:
      turn 0 → {"type":"tool","name":"lookup_order"}  (intake obrigatório)
      depois → {"type":"auto"}
    """
    principal = use_role(role)
    hotset = tools_for_current_principal()
    print(f"principal={principal.sub} role={principal.role} tools={[t['name'] for t in hotset]}")

    messages: list[dict[str, Any]] = [
        {"role": "user", "content": CASE_FACTS},
        {
            "role": "user",
            "content": (
                "Quero reembolso do Wireless Hub do pedido ORD-88421, $129 USD. "
                "Item chegou danificado."
            ),
        },
    ]

    client = None
    if live:
        import anthropic

        client = anthropic.Anthropic()

    for turn in range(max_turns):
        tool_choice: dict[str, Any]
        if turn == 0:
            tool_choice = {"type": "tool", "name": "lookup_order"}
        else:
            tool_choice = {"type": "auto"}

        print(f"\n=== turn {turn} tool_choice={tool_choice} ===")

        if live and client is not None:
            resp = api_create(client, messages, tool_choice, tools=hotset)
            stop = resp.stop_reason
            content = resp.content
        else:
            resp = mock_create(messages, tool_choice)
            stop = resp.stop_reason
            content = resp.content

        print(f"stop_reason={stop}")

        if stop == "end_turn":
            text = extract_text(content)
            print(f"final: {text}")
            return text

        if stop == "refusal":
            return "[refusal] request blocked"

        if stop == "max_tokens":
            return "[max_tokens] incomplete — raise limit or continue"

        if stop != "tool_use":
            return f"[unexpected stop_reason={stop}]"

        tool_uses = extract_tool_uses(content)
        results = run_tools_with_hooks(tool_uses)

        messages.append({"role": "assistant", "content": content_as_dicts(content)})
        messages.append({"role": "user", "content": results})

    return "[safety cap] max_turns — stop_reason ainda é a regra"


def main() -> None:
    parser = argparse.ArgumentParser(description="Acme support agent loop")
    parser.add_argument("--live", action="store_true", help="Call Anthropic API")
    parser.add_argument(
        "--role",
        default="support_l2",
        choices=["support_l1", "support_l2", "finance_approver", "readonly_bot"],
        help="RBAC role for this session (default support_l2)",
    )
    args = parser.parse_args()
    run_support_loop(live=args.live, role=args.role)


if __name__ == "__main__":
    main()
