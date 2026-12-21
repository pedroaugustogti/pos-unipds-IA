package com.acme.lab.inbox.consumer.triage;

import com.acme.lab.agent.ToolLoopEngine;
import com.acme.lab.inbox.domain.triage.RouteReliabilitySnapshot;
import com.acme.lab.inbox.domain.triage.TriageRoutePayload;
import com.acme.lab.inbox.domain.triage.TriageToolInvocation;
import com.acme.lab.inbox.domain.triage.UsageTotalSnapshot;
import com.acme.lab.observability.llm.LlmTurnUsage;
import com.acme.lab.observability.llm.UsageTotals;
import java.util.List;

/** Builder (GoF) para {@link TriageRoutePayload} do router. */
final class RouterTriageRouteBuilder {

  private String channel = "router";
  private String model = "";
  private String intent;
  private boolean resolved;
  private boolean sendEmailOk;
  private List<String> toolsCalled = List.of();
  private int toolRounds;
  private String loopSubtype;
  private long durationMs;
  private int llmTurns;
  private UsageTotalSnapshot usageTotal;
  private String summary;
  private RouteReliabilitySnapshot reliability;
  private List<TriageToolInvocation> tools = List.of();

  RouterTriageRouteBuilder model(String model) {
    this.model = model;
    return this;
  }

  RouterTriageRouteBuilder intent(String intent) {
    this.intent = intent;
    return this;
  }

  RouterTriageRouteBuilder resolved(boolean resolved) {
    this.resolved = resolved;
    return this;
  }

  RouterTriageRouteBuilder sendEmailOk(boolean sendEmailOk) {
    this.sendEmailOk = sendEmailOk;
    return this;
  }

  RouterTriageRouteBuilder toolsCalled(List<String> toolsCalled) {
    this.toolsCalled = toolsCalled != null ? List.copyOf(toolsCalled) : List.of();
    return this;
  }

  RouterTriageRouteBuilder loop(ToolLoopEngine.LoopResult loop, long durationMs) {
    this.toolRounds = loop.toolRounds();
    this.loopSubtype = loop.subtype();
    this.durationMs = durationMs;
    this.llmTurns = loop.turnUsage() != null ? loop.turnUsage().size() : 0;
    this.usageTotal = toUsage(loop.usageTotals());
    return this;
  }

  RouterTriageRouteBuilder summary(String text) {
    if (text != null && text.length() > 2000) {
      this.summary = text.substring(0, 2000);
    } else {
      this.summary = text;
    }
    return this;
  }

  RouterTriageRouteBuilder reliability(RouteReliabilitySnapshot reliability) {
    this.reliability = reliability;
    return this;
  }

  RouterTriageRouteBuilder tools(List<TriageToolInvocation> tools) {
    this.tools = tools != null ? List.copyOf(tools) : List.of();
    return this;
  }

  TriageRoutePayload build() {
    return new TriageRoutePayload(
        channel,
        null,
        null,
        model,
        intent,
        resolved,
        sendEmailOk,
        toolsCalled,
        toolRounds,
        loopSubtype,
        durationMs,
        llmTurns,
        usageTotal,
        summary,
        reliability,
        tools,
        null);
  }

  static String resolveRouteModel(ToolLoopEngine.LoopResult loop) {
    if (loop.turnUsage() != null) {
      for (LlmTurnUsage turn : loop.turnUsage()) {
        if (turn.model() != null && !turn.model().isBlank()) {
          return turn.model();
        }
      }
    }
    return "";
  }

  private static UsageTotalSnapshot toUsage(UsageTotals totals) {
    if (totals == null) {
      return null;
    }
    double cost =
        totals.costUsdEstimated() != null ? totals.costUsdEstimated().doubleValue() : 0.0;
    return new UsageTotalSnapshot(
        totals.inputTokens(),
        totals.outputTokens(),
        totals.cacheReadInputTokens(),
        totals.cacheCreationInputTokens(),
        cost);
  }
}