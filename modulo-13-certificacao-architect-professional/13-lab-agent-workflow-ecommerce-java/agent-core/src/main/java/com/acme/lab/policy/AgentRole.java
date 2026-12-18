package com.acme.lab.policy;

/** Papel do runner (paridade settings + run-case / agent-router). */
public enum AgentRole {
  LEAD("lead"),
  ROUTER("router"),
  SUBAGENT_LOOKUP("subagent_lookup"),
  SUBAGENT_PAYMENT("subagent_payment");

  private final String configKey;

  AgentRole(String configKey) {
    this.configKey = configKey;
  }

  public String configKey() {
    return configKey;
  }
}