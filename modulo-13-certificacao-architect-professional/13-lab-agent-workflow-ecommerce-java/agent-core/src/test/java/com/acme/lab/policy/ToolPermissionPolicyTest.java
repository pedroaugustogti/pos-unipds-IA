package com.acme.lab.policy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ToolPermissionPolicyTest {

  private final ToolPermissionPolicy policy = new ToolPermissionPolicy();

  @Test
  void leadAllowsRefundDeniesExtractEmail() {
    assertTrue(policy.isAllowed(AgentRole.LEAD, "process_refund"));
    assertTrue(policy.isAllowed(AgentRole.LEAD, "lookup_order"));
    assertFalse(policy.isAllowed(AgentRole.LEAD, "extract_email"));
  }

  @Test
  void routerDeniesRefundAllowsRedact() {
    assertFalse(policy.isAllowed(AgentRole.ROUTER, "process_refund"));
    assertTrue(policy.isAllowed(AgentRole.ROUTER, "redact_pii"));
    assertTrue(policy.isAllowed(AgentRole.ROUTER, "send_email"));
  }

  @Test
  void subagentLookupOnlyLookupTools() {
    assertTrue(policy.isAllowed(AgentRole.SUBAGENT_LOOKUP, "lookup_customer"));
    assertFalse(policy.isAllowed(AgentRole.SUBAGENT_LOOKUP, "verify_payment"));
    assertFalse(policy.isAllowed(AgentRole.SUBAGENT_LOOKUP, "process_refund"));
  }

  @Test
  void subagentsNeverReceiveProcessRefund() {
    assertFalse(policy.isAllowed(AgentRole.SUBAGENT_LOOKUP, "process_refund"));
    assertFalse(policy.isAllowed(AgentRole.SUBAGENT_PAYMENT, "process_refund"));
    assertFalse(policy.isAllowed(AgentRole.SUBAGENT_PAYMENT, "send_email"));
  }

  @Test
  void patternPrefix() {
    assertTrue(ToolPermissionPolicy.matchesPattern("lookup_*", "lookup_order"));
    assertFalse(ToolPermissionPolicy.matchesPattern("lookup_*", "process_refund"));
    assertTrue(ToolPermissionPolicy.matchesPattern("report_*", "report_product_issue"));
  }
}