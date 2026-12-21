package com.acme.lab.hooks.observe;

import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.hooks.model.ToolInvocationTrace;
import com.acme.lab.hooks.outcome.ToolResultOutcome;
import com.acme.lab.hooks.spi.ToolHook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;


/** Chain of Responsibility: alimenta {@link ToolInvocationTrace} no pós-tool. */
@Component
public class ToolInvocationTraceHook implements ToolHook {

  private static final Logger log = LoggerFactory.getLogger(ToolInvocationTraceHook.class);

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
    Boolean ok = ToolResultOutcome.inferOk(result);
    String okLabel = ok == null ? "unknown" : ok ? "ok" : "fail";
    String email = context.emailId() != null ? context.emailId() : "-";
    log.info(
        "tool_hook_done emailId={} name={} status={} input={} result={}",
        email,
        shortName(toolName),
        okLabel,
        truncate(toolInputJson),
        truncate(result));
    return result;
  }

  public static String shortName(String toolName) {
    if (toolName == null) {
      return "";
    }
    int idx = toolName.lastIndexOf("__");
    return idx >= 0 ? toolName.substring(idx + 2) : toolName;
  }

  private static String truncate(String value) {
    if (value == null) {
      return "";
    }
    int max = 350;
    return value.length() <= max ? value : value.substring(0, max) + "…";
  }
}