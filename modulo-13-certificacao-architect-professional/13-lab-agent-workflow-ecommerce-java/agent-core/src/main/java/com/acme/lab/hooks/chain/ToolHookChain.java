package com.acme.lab.hooks.chain;

import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.hooks.observe.McpAuditToolHook;
import com.acme.lab.hooks.observe.ToolInvocationTraceHook;
import com.acme.lab.hooks.policy.RefundPreToolHook;
import com.acme.lab.hooks.policy.SendEmailPolicyHook;
import com.acme.lab.hooks.spi.ToolHook;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;


@Component
public class ToolHookChain {

  private final List<ToolHook> hooks;

  public ToolHookChain(
      RefundPreToolHook refundPreToolHook,
      SendEmailPolicyHook sendEmailPolicyHook,
      ToolInvocationTraceHook toolInvocationTraceHook,
      McpAuditToolHook mcpAuditToolHook) {
    this.hooks =
        List.of(refundPreToolHook, sendEmailPolicyHook, toolInvocationTraceHook, mcpAuditToolHook);
  }

  public Optional<String> runBefore(
      String toolName, String toolInputJson, ToolExecutionContext context) {
    for (ToolHook hook : hooks) {
      Optional<String> denied = hook.beforeCall(toolName, toolInputJson, context);
      if (denied.isPresent()) {
        return denied;
      }
    }
    return Optional.empty();
  }

  public String runAfter(
      String toolName, String toolInputJson, String result, ToolExecutionContext context) {
    String current = result;
    for (ToolHook hook : hooks) {
      current = hook.afterCall(toolName, toolInputJson, current, context);
    }
    return current;
  }
}