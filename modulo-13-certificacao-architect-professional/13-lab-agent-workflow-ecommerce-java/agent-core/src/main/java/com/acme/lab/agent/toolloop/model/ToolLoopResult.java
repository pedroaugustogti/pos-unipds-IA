package com.acme.lab.agent.toolloop.model;

import com.acme.lab.observability.llm.LlmTurnUsage;
import com.acme.lab.observability.llm.UsageTotals;
import java.util.List;

public record ToolLoopResult(
    String finalText,
    String subtype,
    String stopReason,
    int toolRounds,
    List<String> problems,
    List<LlmTurnUsage> turnUsage,
    UsageTotals usageTotals) {}