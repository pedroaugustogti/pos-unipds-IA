package com.acme.lab.agent.toolloop.enums;

import java.util.Locale;

/** Padrões de texto que sugerem “plano narrado” em vez de tool calling nativo. */
public enum NarratedToolPlanPattern {
  STEP_LABEL("chamada 1"),
  MARKDOWN_FENCE("```"),
  XML_INVOKE("<invoke");

  private final String fragment;

  NarratedToolPlanPattern(String fragment) {
    this.fragment = fragment;
  }

  public boolean matches(CharSequence text) {
    if (text == null || text.isEmpty()) {
      return false;
    }
    return text.toString().toLowerCase(Locale.ROOT).contains(fragment);
  }
}