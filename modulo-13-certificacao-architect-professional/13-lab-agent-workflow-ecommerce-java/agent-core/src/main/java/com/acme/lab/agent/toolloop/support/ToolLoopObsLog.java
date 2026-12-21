package com.acme.lab.agent.toolloop.support;

/** Truncagem consistente nos logs do loop. */
public final class ToolLoopObsLog {

  public static final int MAX_ARG_CHARS = 400;
  public static final int MAX_RESULT_CHARS = 300;
  public static final int MAX_TEXT_CHARS = 240;

  private ToolLoopObsLog() {}

  public static String truncate(String value, int max) {
    if (value == null) {
      return "";
    }
    String s = value.strip();
    if (s.length() <= max) {
      return s;
    }
    return s.substring(0, max) + "…";
  }
}