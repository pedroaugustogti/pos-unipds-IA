package com.acme.lab.agent.toolloop;

import com.acme.lab.agent.toolloop.enums.ToolLoopChannel;
import com.acme.lab.agent.toolloop.enums.ToolLoopToolUsePolicy;
import com.acme.lab.agent.toolloop.llm.ToolLoopLlmCaller;
import com.acme.lab.agent.toolloop.model.ToolLoopResult;
import com.acme.lab.agent.toolloop.observe.ToolLoopRunSummarizer;
import com.acme.lab.agent.toolloop.prompt.ToolLoopChatOptionsFactory;
import com.acme.lab.agent.toolloop.prompt.ToolLoopPromptFactory;
import com.acme.lab.agent.toolloop.result.ToolLoopResultAssembler;
import com.acme.lab.agent.toolloop.router.ToolLoopRouterReplyCompletion;
import com.acme.lab.agent.toolloop.tool.ToolLoopToolRoundExecutor;
import com.acme.lab.agent.ToolLoopRequest;
import java.util.List;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;


@Component
public class ToolLoopCoordinator {

  private static final int MAX_ROUTER_CORRECTION_PASSES = 3;

  private final ToolLoopPromptFactory promptFactory;
  private final ToolLoopChatOptionsFactory chatOptionsFactory;
  private final ToolLoopLlmCaller llmCaller;
  private final ToolLoopToolRoundExecutor toolRoundExecutor;
  private final ToolLoopResultAssembler resultAssembler;
  private final ToolLoopRunSummarizer runSummarizer;
  private final ToolLoopRouterReplyCompletion routerReplyCompletion;

  public ToolLoopCoordinator(
      ToolLoopPromptFactory promptFactory,
      ToolLoopChatOptionsFactory chatOptionsFactory,
      ToolLoopLlmCaller llmCaller,
      ToolLoopToolRoundExecutor toolRoundExecutor,
      ToolLoopResultAssembler resultAssembler,
      ToolLoopRunSummarizer runSummarizer,
      ToolLoopRouterReplyCompletion routerReplyCompletion) {
    this.promptFactory = promptFactory;
    this.chatOptionsFactory = chatOptionsFactory;
    this.llmCaller = llmCaller;
    this.toolRoundExecutor = toolRoundExecutor;
    this.resultAssembler = resultAssembler;
    this.runSummarizer = runSummarizer;
    this.routerReplyCompletion = routerReplyCompletion;
  }

  public ToolLoopResult run(ToolLoopRequest request) {
	  
    String channel = ToolLoopChannel.resolve(request.channel());
    int maxTurns = Math.max(1, request.maxTurns());

    List<ToolCallback> tools = promptFactory.toolList(request);
    ToolCallingChatOptions autoOptions = chatOptionsFactory.create(tools, request);
    ToolCallingChatOptions firstTurnOptions = chatOptionsFactory.create(tools, request, ToolLoopToolUsePolicy.FORCE_ANY);
    Prompt initial = promptFactory.initialPrompt(request, firstTurnOptions);

    ToolLoopRunState state = new ToolLoopRunState(channel, maxTurns, initial);

    llmCaller.callAndAudit(state);
    runToolPipelineUntilIdle(state, request, tools, autoOptions);

    ToolLoopResult result =
        resultAssembler.assemble(
            state.response(),
            state.prompt(),
            state.toolRounds(),
            state.problems(),
            state.turnUsage());
    runSummarizer.summarize(state, result);
    return result;
  }

  private void runToolPipelineUntilIdle(
      ToolLoopRunState state,
      ToolLoopRequest request,
      List<ToolCallback> tools,
      ToolCallingChatOptions autoOptions) {
    int routerCorrections = 0;

    while (true) {
      if (routerReplyCompletion.recoverMissingNativeToolUse(state, request, tools)) {
        if (++routerCorrections > MAX_ROUTER_CORRECTION_PASSES) {
          return;
        }
        continue;
      }

      runToolRounds(state, request, autoOptions);

      if (state.stoppedByReturnDirect()) {
        return;
      }
      if (routerReplyCompletion.recoverNarratedPlanAfterTools(state, request, tools)) {
        if (++routerCorrections > MAX_ROUTER_CORRECTION_PASSES) {
          return;
        }
        runToolRounds(state, request, autoOptions);
        if (state.stoppedByReturnDirect()) {
          return;
        }
      }
      if (!routerReplyCompletion.ensureSendEmailIfNeeded(state, request, tools, autoOptions)) {
        return;
      }

      if (++routerCorrections > MAX_ROUTER_CORRECTION_PASSES) {
        return;
      }
    }
  }

  private void runToolRounds(
      ToolLoopRunState state, ToolLoopRequest request, ToolCallingChatOptions autoOptions) {
    while (state.hasToolCalls() && !state.stoppedByReturnDirect()) {
      boolean continueLoop = toolRoundExecutor.executeRound(state, request, autoOptions);
      if (!continueLoop) {
        break;
      }
    }
  }
}