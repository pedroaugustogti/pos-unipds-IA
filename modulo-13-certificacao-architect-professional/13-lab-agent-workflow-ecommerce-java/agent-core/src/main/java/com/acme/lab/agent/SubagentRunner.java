package com.acme.lab.agent;

import com.acme.lab.agent.toolloop.model.ToolLoopResult;
import com.acme.lab.config.LabProperties;
import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.hooks.model.ToolInvocationRecord;
import com.acme.lab.hooks.model.ToolInvocationTrace;
import com.acme.lab.observability.llm.LlmTurnUsage;
import com.acme.lab.observability.llm.UsageTotals;
import com.acme.lab.policy.ToolCallbackFactory;
import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

@Service
public class SubagentRunner {

  private static final Logger log = LoggerFactory.getLogger(SubagentRunner.class);

  private final ToolLoopEngine toolLoopEngine;
  private final ToolCallbackFactory toolCallbackFactory;
  private final AgentPromptLoader promptLoader;
  private final LabProperties labProperties;

  public SubagentRunner(
      ToolLoopEngine toolLoopEngine,
      ToolCallbackFactory toolCallbackFactory,
      AgentPromptLoader promptLoader,
      LabProperties labProperties) {
    this.toolLoopEngine = toolLoopEngine;
    this.toolCallbackFactory = toolCallbackFactory;
    this.promptLoader = promptLoader;
    this.labProperties = labProperties;
  }

  public SubagentResult run(SubagentDefinition definition, String userBrief, ToolCallback[] rawTools)
      throws IOException {
    String systemPrompt = promptLoader.load(definition.promptClasspath());
    ToolInvocationTrace trace = ToolInvocationTrace.enabled();
    ToolCallback[] scopedTools =
        toolCallbackFactory.forRole(
            definition.role(), rawTools, ToolExecutionContext.forSubagent(trace));

    ToolLoopRequest request =
        ToolLoopRequest.subagent(
            definition.channel(),
            systemPrompt,
            userBrief,
            scopedTools,
            definition.maxTurns(),
            labProperties.compactToolResultMaxChars(),
            labProperties.historyRollupEnabled());

    log.info("subagent start channel={} maxTurns={}", definition.channel(), definition.maxTurns());
    ToolLoopResult loop = toolLoopEngine.run(request);
    log.info("subagent end channel={} subtype={}", definition.channel(), loop.subtype());
    return new SubagentResult(
        definition,
        loop.finalText(),
        loop.subtype(),
        loop.problems(),
        loop.turnUsage(),
        loop.usageTotals(),
        trace.snapshot());
  }

  public record SubagentResult(
      SubagentDefinition definition,
      String summary,
      String subtype,
      List<String> problems,
      List<LlmTurnUsage> turnUsage,
      UsageTotals usageTotals,
      List<ToolInvocationRecord> toolInvocations) {

    public SubagentResult {
      toolInvocations = toolInvocations != null ? toolInvocations : List.of();
    }
  }
}