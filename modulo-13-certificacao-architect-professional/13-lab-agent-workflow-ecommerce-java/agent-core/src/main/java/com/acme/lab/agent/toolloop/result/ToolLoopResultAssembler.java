package com.acme.lab.agent.toolloop.result;

import com.acme.lab.agent.toolloop.enums.ToolLoopOutcomeSubtype;
import com.acme.lab.agent.toolloop.enums.ToolLoopStopReason;
import com.acme.lab.agent.toolloop.model.ToolLoopResult;
import com.acme.lab.observability.llm.LlmTurnUsage;
import com.acme.lab.observability.llm.UsageTotals;
import java.util.List;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;


@Component
public class ToolLoopResultAssembler {

  private final ToolLoopFinalTextExtractor finalTextExtractor;

  public ToolLoopResultAssembler(ToolLoopFinalTextExtractor finalTextExtractor) {
    this.finalTextExtractor = finalTextExtractor;
  }

  public ToolLoopResult assemble(
      ChatResponse response,
      Prompt prompt,
      int toolRounds,
      List<String> problems,
      List<LlmTurnUsage> turnUsage) {
    String finalText = finalTextExtractor.extract(response, prompt);
    ToolLoopOutcomeSubtype subtype = ToolLoopOutcomeSubtype.fromProblems(problems);
    UsageTotals totals = UsageTotals.fromTurns(turnUsage);
    String stopReason = ToolLoopStopReason.resolve(problems);
    return new ToolLoopResult(
        finalText,
        subtype.wireValue(),
        stopReason,
        toolRounds,
        problems,
        turnUsage,
        totals);
  }
}