package com.acme.lab.hooks.outcome;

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
    if (lower.contains("timeoutexception")
        || lower.contains("reactiveexception")
        || lower.contains("exception while tool calling")
        || lower.contains("did not observe any item or terminal signal")) {
      return false;
    }
    if (lower.contains("\"ok\":false")
        || lower.contains("\\\"ok\\\":false")
        || lower.contains("ownership_mismatch")
        || lower.contains("claimant_required")
        || lower.contains("send_email_denied")
        || lower.contains("exige template_vars")) {
      return false;
    }
    if (lower.contains("\"error\"")
        && !lower.contains("\"order_number\":")
        && !lower.contains("\"order_id\":")
        && !lower.contains("\\\"order_number\\\"")
        && !lower.contains("\\\"order_id\\\"")) {
      return false;
    }
    if (lower.contains("\"ok\":true")
        || lower.contains("\\\"ok\\\":true")
        || lower.contains("\"status\":\"sent\"")
        || lower.contains("\\\"status\\\":\\\"sent\\\"")) {
      return true;
    }
    if (lower.contains("\"order_number\":")
        || lower.contains("\"order_id\":")
        || lower.contains("\\\"order_number\\\"")
        || lower.contains("\\\"order_id\\\"")) {
      return true;
    }
    return null;
  }
}