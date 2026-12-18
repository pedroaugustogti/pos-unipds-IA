package com.acme.lab.policy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

/** Epic G.5 — superfície MCP de subagent sem {@code process_refund}. */
class ToolCallbackFactorySubagentTest {

  private final ToolPermissionPolicy policy = new ToolPermissionPolicy();

  @Test
  void subagentFilteredSurfaceNeverIncludesRefund() {
    ToolCallback[] raw =
        new ToolCallback[] {
          stub("lookup_customer"), stub("process_refund"), stub("send_email")
        };
    assertTrue(containsShortName(policy.filter(AgentRole.SUBAGENT_LOOKUP, raw), "lookup_customer"));
    assertFalse(containsShortName(policy.filter(AgentRole.SUBAGENT_LOOKUP, raw), "process_refund"));
    assertFalse(containsShortName(policy.filter(AgentRole.SUBAGENT_PAYMENT, raw), "process_refund"));
    assertFalse(containsShortName(policy.filter(AgentRole.SUBAGENT_PAYMENT, raw), "send_email"));
  }

  private static boolean containsShortName(ToolCallback[] tools, String shortName) {
    for (ToolCallback t : tools) {
      String n = t.getToolDefinition().name();
      if (shortName.equals(n)) {
        return true;
      }
    }
    return false;
  }

  private static ToolCallback stub(String name) {
    return new ToolCallback() {
      @Override
      public ToolDefinition getToolDefinition() {
        return ToolDefinition.builder()
            .name(name)
            .description("x")
            .inputSchema("{}")
            .build();
      }

      @Override
      public String call(String toolInput) {
        return "{}";
      }
    };
  }
}