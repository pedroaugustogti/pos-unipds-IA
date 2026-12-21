package com.acme.lab.policy;

import com.acme.lab.hooks.callback.HookedToolCallbacks;
import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.hooks.chain.ToolHookChain;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

/**
 * Composition root MCP: filtro por papel → gate HITL em {@code process_refund} → audit.
 */
@Service
public class ToolCallbackFactory {

  private static final Logger log = LoggerFactory.getLogger(ToolCallbackFactory.class);

  private final ToolPermissionPolicy permissionPolicy;
  private final ToolHookChain toolHookChain;

  public ToolCallbackFactory(
      ToolPermissionPolicy permissionPolicy,
      ToolHookChain toolHookChain) {
    this.permissionPolicy = permissionPolicy;
    this.toolHookChain = toolHookChain;
  }

  public ToolCallback[] forRole(AgentRole role, ToolCallback[] raw, ToolExecutionContext context) {
    ToolCallback[] filtered = permissionPolicy.filter(role, raw);
    if (filtered.length < (raw != null ? raw.length : 0)) {
      log.info(
          "tool_surface role={} exposed={} of {}",
          role,
          filtered.length,
          raw != null ? raw.length : 0);
    }
    return HookedToolCallbacks.wrap(filtered, toolHookChain, context);
  }
}