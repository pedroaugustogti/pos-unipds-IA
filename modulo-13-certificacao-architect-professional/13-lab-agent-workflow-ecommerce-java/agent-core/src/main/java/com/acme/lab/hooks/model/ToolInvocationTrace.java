package com.acme.lab.hooks.model;

import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.hooks.outcome.ToolResultOutcome;
import java.util.ArrayList;
import java.util.List;


/** Collected tool calls per {@link ToolExecutionContext} (router triage). */
public final class ToolInvocationTrace {

  private static final int MAX_FIELD = 2000;

  private final boolean enabled;
  private final List<ToolInvocationRecord> records = new ArrayList<>();

  private ToolInvocationTrace(boolean enabled) {
    this.enabled = enabled;
  }

  public static ToolInvocationTrace enabled() {
    return new ToolInvocationTrace(true);
  }

  public static ToolInvocationTrace disabled() {
    return new ToolInvocationTrace(false);
  }

  public void record(String toolName, String input, String result) {
    if (!enabled) {
      return;
    }
    records.add(
        new ToolInvocationRecord(
            toolName,
            ToolResultOutcome.inferOk(result),
            truncate(input),
            truncate(result != null ? result : "")));
  }

  public List<ToolInvocationRecord> snapshot() {
    return List.copyOf(records);
  }

  public boolean isCollecting() {
    return enabled;
  }

  private static String truncate(String value) {
    if (value == null) {
      return null;
    }
    return value.length() <= MAX_FIELD ? value : value.substring(0, MAX_FIELD);
  }
}