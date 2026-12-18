package com.acme.lab.eval.reliability;

import com.acme.lab.hooks.ToolInvocationRecord;

/** Ferramenta observada no router (paridade {@code route.tools[]} do lab 11). */
public record RouterToolCall(String name, Boolean ok, String input, String result) {

  public static RouterToolCall fromTrace(ToolInvocationRecord record) {
    return new RouterToolCall(
        shortTool(record.name()), record.ok(), record.input(), record.result());
  }

  public static RouterToolCall nameOnly(String rawName) {
    return new RouterToolCall(shortTool(rawName), null, null, "");
  }

  public static String shortTool(String name) {
    if (name == null) {
      return "";
    }
    return name.replaceFirst("^mcp__ecommerce__", "").trim();
  }
}