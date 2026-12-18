package com.acme.lab.caseflow;

import com.acme.lab.agent.ToolLoopEngine;
import com.acme.lab.agent.ToolLoopRequest;
import com.acme.lab.config.LabProperties;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

/** Lead runner — delega para {@link ToolLoopEngine} (paridade {@code run-case.ts}). */
@Service
public class LeadToolLoop {

  private final ToolLoopEngine toolLoopEngine;
  private final LabProperties labProperties;

  public LeadToolLoop(ToolLoopEngine toolLoopEngine, LabProperties labProperties) {
    this.toolLoopEngine = toolLoopEngine;
    this.labProperties = labProperties;
  }

  public AgentLoopResult run(String userPrompt, ToolCallback[] tools) {
    ToolLoopRequest request =
        ToolLoopRequest.lead(
            userPrompt,
            tools,
            labProperties.maxToolTurns(),
            labProperties.compactToolResultMaxChars(),
            labProperties.historyRollupEnabled());
    return AgentLoopResult.from(toolLoopEngine.run(request));
  }
}