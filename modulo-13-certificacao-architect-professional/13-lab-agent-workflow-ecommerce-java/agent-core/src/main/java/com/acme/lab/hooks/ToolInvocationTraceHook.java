package com.acme.lab.hooks;

import org.springframework.stereotype.Component;

/** Chain of Responsibility: alimenta {@link ToolInvocationTrace} no pós-tool. */
@Component
public class ToolInvocationTraceHook implements ToolHook {

  @Override
  public java.util.Optional<String> beforeCall(
      String toolName, String toolInputJson, ToolExecutionContext context) {
    return java.util.Optional.empty();
  }

  @Override
  public String afterCall(
      String toolName, String toolInputJson, String result, ToolExecutionContext context) {
    if (context.toolTraces().isCollecting()) {
      context.toolTraces().record(toolName, toolInputJson, result);
    }
    return result;
  }
}