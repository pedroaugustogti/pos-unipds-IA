package com.acme.lab.agent.toolloop.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Nomes wire das tools MCP Java ({@code EcommerceMcpTools}). */
public enum EcommerceMcpToolName {
  LOOKUP_CUSTOMER("lookup_customer"),
  LOOKUP_ORDER("lookup_order"),
  VERIFY_PAYMENT("verify_payment"),
  PROCESS_REFUND("process_refund"),
  REDACT_PII("redact_pii"),
  REPORT_DELIVERY_DELAY("report_delivery_delay"),
  REPORT_PRODUCT_ISSUE("report_product_issue"),
  SEND_EMAIL("send_email"),
  EXTRACT_EMAIL("extract_email");

  private final String wireName;

  EcommerceMcpToolName(String wireName) {
    this.wireName = wireName;
  }

  public String wireName() {
    return wireName;
  }

  private static final Set<String> WIRE_NAMES =
      Arrays.stream(values()).map(EcommerceMcpToolName::wireName).collect(Collectors.toSet());

  public static boolean isKnownWireName(String name) {
    return name != null && WIRE_NAMES.contains(name);
  }

  /** Texto do assistente cita nome de tool sem {@code tool_use} nativo. */
  public static boolean anyWireNameMentionedIn(CharSequence text) {
    if (text == null || text.isEmpty()) {
      return false;
    }
    String lower = text.toString().toLowerCase(Locale.ROOT);
    for (EcommerceMcpToolName tool : values()) {
      if (lower.contains(tool.wireName)) {
        return true;
      }
    }
    return false;
  }
}