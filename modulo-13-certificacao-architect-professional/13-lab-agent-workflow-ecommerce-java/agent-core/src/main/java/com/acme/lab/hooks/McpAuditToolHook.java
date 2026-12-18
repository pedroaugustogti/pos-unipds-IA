package com.acme.lab.hooks;

import com.acme.lab.observability.CaseAuditLogger;
import org.springframework.stereotype.Component;

@Component
public class McpAuditToolHook implements ToolHook {

  private final CaseAuditLogger audit;

  public McpAuditToolHook(CaseAuditLogger audit) {
    this.audit = audit;
  }

  @Override
  public java.util.Optional<String> beforeCall(
      String toolName, String toolInputJson, ToolExecutionContext context) {
    audit.preTool(toolName);
    return java.util.Optional.empty();
  }

  @Override
  public String afterCall(
      String toolName, String toolInputJson, String result, ToolExecutionContext context) {
    audit.postTool(toolName);
    return result;
  }
}