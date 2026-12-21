package com.acme.lab.agent.toolloop.llm;

import com.acme.lab.agent.toolloop.model.ToolLoopLlmCallOutcome;
import com.acme.lab.agent.toolloop.observe.ToolLoopPostLlmObserver;
import com.acme.lab.agent.toolloop.observe.ToolLoopTurnAuditor;
import com.acme.lab.agent.toolloop.ToolLoopRunState;
import com.acme.lab.observability.llm.LlmTurnUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;


@Component
public class ToolLoopLlmCaller {

  private final ChatModel chatModel;
  private final ToolLoopLlmTurnRecorder turnRecorder;
  private final ToolLoopTurnAuditor turnAuditor;
  private final ToolLoopPostLlmObserver postLlmObserver;

  public ToolLoopLlmCaller(
      ChatModel chatModel,
      ToolLoopLlmTurnRecorder turnRecorder,
      ToolLoopTurnAuditor turnAuditor,
      ToolLoopPostLlmObserver postLlmObserver) {
    this.chatModel = chatModel;
    this.turnRecorder = turnRecorder;
    this.turnAuditor = turnAuditor;
    this.postLlmObserver = postLlmObserver;
  }

  public ToolLoopLlmCallOutcome call(ToolLoopRunState state) {
    long t0 = System.currentTimeMillis();
    ChatResponse response = chatModel.call(state.prompt());
    state.response(response);
    return new ToolLoopLlmCallOutcome(response, System.currentTimeMillis() - t0);
  }

  /** Turno, custo, caseEnd e log de tool selection. */
  public LlmTurnUsage auditTurn(ToolLoopRunState state, ToolLoopLlmCallOutcome outcome) {
    int turn = state.nextLlmTurn();
    LlmTurnUsage row =
        turnRecorder.record(turn, outcome.response(), outcome.latencyMs());
    state.addTurnUsage(row);
    turnAuditor.llmTurn(state.channel(), row);
    postLlmObserver.afterLlmTurn(state, row, outcome.response());
    return row;
  }

  public LlmTurnUsage callAndAudit(ToolLoopRunState state) {
    return auditTurn(state, call(state));
  }
}