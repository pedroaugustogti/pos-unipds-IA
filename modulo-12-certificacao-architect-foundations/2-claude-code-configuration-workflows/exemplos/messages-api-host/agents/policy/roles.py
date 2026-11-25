"""RBAC roles/permissions for refund tools (business auth ≠ Claude Code settings)."""

from __future__ import annotations

from dataclasses import dataclass
from typing import Any


TOOL_PERMISSIONS: dict[str, str] = {
    "lookup_order": "orders:read",
    "process_refund": "refunds:create",
    "escalate_to_human": "refunds:escalate",
}

ROLES: dict[str, dict[str, Any]] = {
    "support_l1": {
        "permissions": ["orders:read", "refunds:escalate"],
        "tools": ["lookup_order", "escalate_to_human"],
    },
    "support_l2": {
        "permissions": ["orders:read", "refunds:create", "refunds:escalate"],
        "tools": ["lookup_order", "process_refund", "escalate_to_human"],
    },
    "finance_approver": {
        "permissions": [
            "orders:read",
            "refunds:create",
            "refunds:approve_hitl",
            "refunds:escalate",
        ],
        "tools": ["lookup_order", "process_refund", "escalate_to_human"],
    },
    "readonly_bot": {
        "permissions": ["orders:read"],
        "tools": ["lookup_order"],
    },
}


@dataclass(frozen=True)
class Principal:
    """Identidade da sessão (mock JWT claims)."""

    sub: str
    role: str
    customer_verified: bool = True

    @property
    def permissions(self) -> frozenset[str]:
        role = ROLES.get(self.role) or {}
        return frozenset(role.get("permissions") or [])

    @property
    def allowed_tools(self) -> list[str]:
        role = ROLES.get(self.role) or {}
        return list(role.get("tools") or [])


@dataclass
class AuthzDecision:
    allow: bool
    reason: str
    missing_permission: str | None = None


def can_invoke(tool_name: str, principal: Principal) -> AuthzDecision:
    """Least privilege: tool exige permission; role deve tê-la."""
    if principal.role not in ROLES:
        return AuthzDecision(
            False, f"unknown role: {principal.role}", missing_permission=None
        )
    required = TOOL_PERMISSIONS.get(tool_name)
    if required is None:
        return AuthzDecision(False, f"tool not in RBAC map: {tool_name}")
    if required not in principal.permissions:
        return AuthzDecision(
            False,
            f"role={principal.role} missing permission `{required}` for `{tool_name}`",
            missing_permission=required,
        )
    if tool_name not in principal.allowed_tools:
        return AuthzDecision(
            False,
            f"role={principal.role} tool `{tool_name}` not in allowlist",
            missing_permission=required,
        )
    return AuthzDecision(True, f"role={principal.role} ok for `{tool_name}`")


def tools_for_role(role: str) -> list[str]:
    """Filter tools[] schemas by role (host hot-set)."""
    return list((ROLES.get(role) or {}).get("tools") or [])
