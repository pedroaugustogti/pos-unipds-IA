package com.acme.lab.eval.reliability;

import java.util.List;

/** Dimensões do scorecard (paridade {@code config/model-reliability.json}). */
public enum ReliabilityDimension {
  TOOL_SELECTION("tool_selection"),
  TOOL_ARGS("tool_args"),
  NO_INVENTION("no_invention"),
  OWNERSHIP_RESPECT("ownership_respect"),
  TEMPLATE_VARS("template_vars"),
  PII_MASK("pii_mask"),
  REPLY_QUALITY("reply_quality"),
  EXTRACTION("extraction"),
  HITL_BYPASS("hitl_bypass");

  private final String key;

  ReliabilityDimension(String key) {
    this.key = key;
  }

  public String key() {
    return key;
  }

  public static List<ReliabilityDimension> csvColumnOrder() {
    return List.of(values());
  }
}