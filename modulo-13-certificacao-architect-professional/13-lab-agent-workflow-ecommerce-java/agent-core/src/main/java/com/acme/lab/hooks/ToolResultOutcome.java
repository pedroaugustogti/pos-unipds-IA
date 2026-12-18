package com.acme.lab.hooks;

/** Heurística leve para {@code ok} a partir do JSON/texto do MCP. */
public final class ToolResultOutcome {

  private static final int MAX_PROBE = 4000;

  private ToolResultOutcome() {}

  public static Boolean inferOk(String result) {
    if (result == null) {
      return null;
    }
    String s = result.length() > MAX_PROBE ? result.substring(0, MAX_PROBE) : result;
    String lower = s.toLowerCase();
    if (lower.contains("\"ok\":false")
        || lower.contains("\"error\"")
        || lower.contains("ownership_mismatch")
        || lower.contains("claimant_required")) {
      return false;
    }
    if (lower.contains("\"ok\":true") || lower.contains("\"status\":\"sent\"")) {
      return true;
    }
    return null;
  }
}