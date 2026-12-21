package com.acme.lab.agent.toolloop.llm;

import com.acme.lab.observability.llm.CostEstimator;
import com.acme.lab.observability.llm.LlmTurnUsage;
import com.acme.lab.observability.llm.TurnUsageCollector;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;

@Component
public class ToolLoopLlmTurnRecorder {

  private final CostEstimator costEstimator;

  public ToolLoopLlmTurnRecorder(CostEstimator costEstimator) {
    this.costEstimator = costEstimator;
  }

  public LlmTurnUsage record(int turn, ChatResponse response, long latencyMs) {
    TurnUsageCollector.TokenCounts tokens = TurnUsageCollector.extractTokens(response);
    String model = TurnUsageCollector.resolveModel(response);
    CostEstimator.UsageSnapshot snap =
        new CostEstimator.UsageSnapshot(
            tokens.input(), tokens.output(), tokens.cacheRead(), tokens.cacheCreation());
    CostEstimator.TurnCost priced = costEstimator.turnCost(model, snap);
    return TurnUsageCollector.fromResponse(turn, response, latencyMs, priced);
  }
}