package com.acme.lab.caseflow;

import com.acme.lab.agent.SubagentRunner;
import com.acme.lab.agent.toolloop.model.ToolLoopResult;
import com.acme.lab.hooks.model.ToolInvocationRecord;
import com.acme.lab.observability.llm.LlmTurnUsage;
import com.acme.lab.observability.llm.UsageTotals;
import java.util.ArrayList;
import java.util.List;

/** Resultado unificado de um loop LLM (lead ou subagent). */
public record AgentLoopResult(
    String finalText,
    String subtype,
    String stopReason,
    int toolRounds,
    List<String> problems,
    List<LlmTurnUsage> turnUsage,
    UsageTotals usageTotals,
    List<ToolInvocationRecord> toolInvocations) {

  public AgentLoopResult {
    toolInvocations = toolInvocations != null ? toolInvocations : List.of();
  }

  public AgentLoopResult withToolInvocations(List<ToolInvocationRecord> tools) {
    return new AgentLoopResult(
        finalText,
        subtype,
        stopReason,
        toolRounds,
        problems,
        turnUsage,
        usageTotals,
        tools);
  }

  public AgentLoopResult withStopReason(String stopReason) {
    return new AgentLoopResult(
        finalText, subtype, stopReason, toolRounds, problems, turnUsage, usageTotals, toolInvocations);
  }

  public static AgentLoopResult from(SubagentRunner.SubagentResult subagent) {
    return new AgentLoopResult(
        subagent.summary(),
        subagent.subtype(),
        null,
        0,
        subagent.problems(),
        subagent.turnUsage(),
        subagent.usageTotals(),
        subagent.toolInvocations());
  }

  public static AgentLoopResult from(ToolLoopResult engine) {
    return new AgentLoopResult(
        engine.finalText(),
        engine.subtype(),
        engine.stopReason(),
        engine.toolRounds(),
        engine.problems(),
        engine.turnUsage(),
        engine.usageTotals(),
        List.of());
  }

  public static AgentLoopResult mergePhases(
      AgentLoopResult lead, AgentLoopResult lookup, AgentLoopResult payment) {
    List<String> problems = new ArrayList<>(lead.problems());
    problems.addAll(lookup.problems());
    problems.addAll(payment.problems());

    List<LlmTurnUsage> turns = new ArrayList<>();
    turns.addAll(lookup.turnUsage());
    turns.addAll(payment.turnUsage());
    turns.addAll(lead.turnUsage());

    List<ToolInvocationRecord> tools = new ArrayList<>();
    tools.addAll(lookup.toolInvocations());
    tools.addAll(payment.toolInvocations());
    tools.addAll(lead.toolInvocations());

    String subtype = lead.subtype();
    if (!"success".equals(lookup.subtype()) || !"success".equals(payment.subtype())) {
      subtype = "partial";
    }

    return new AgentLoopResult(
        lead.finalText(),
        subtype,
        lead.stopReason(),
        lead.toolRounds(),
        problems,
        turns,
        UsageTotals.fromTurns(turns),
        tools);
  }
}