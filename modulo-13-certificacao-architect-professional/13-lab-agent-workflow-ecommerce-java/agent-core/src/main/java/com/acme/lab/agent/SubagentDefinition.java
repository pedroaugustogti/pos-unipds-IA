package com.acme.lab.agent;

import com.acme.lab.policy.AgentRole;

/** Perfis espelhando `.claude/agents/*.md` do lab 11. */
public enum SubagentDefinition {
  CUSTOMER_LOOKUP(
      AgentRole.SUBAGENT_LOOKUP, "prompts/agents/customer-lookup.md", 3, "subagent_lookup"),
  PAYMENT_CHECK(
      AgentRole.SUBAGENT_PAYMENT, "prompts/agents/payment-check.md", 4, "subagent_payment");

  private final AgentRole role;
  private final String promptClasspath;
  private final int maxTurns;
  private final String channel;

  SubagentDefinition(AgentRole role, String promptClasspath, int maxTurns, String channel) {
    this.role = role;
    this.promptClasspath = promptClasspath;
    this.maxTurns = maxTurns;
    this.channel = channel;
  }

  public AgentRole role() {
    return role;
  }

  public String promptClasspath() {
    return promptClasspath;
  }

  public int maxTurns() {
    return maxTurns;
  }

  public String channel() {
    return channel;
  }
}