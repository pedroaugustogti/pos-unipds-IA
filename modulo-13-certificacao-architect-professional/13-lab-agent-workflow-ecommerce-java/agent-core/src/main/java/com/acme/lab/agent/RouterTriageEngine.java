package com.acme.lab.agent;

import com.acme.lab.agent.toolloop.model.ToolLoopResult;
import com.acme.lab.config.LabProperties;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

@Service
public class RouterTriageEngine {

  private final ToolLoopEngine toolLoopEngine;
  private final RouterProfile routerProfile;
  private final LabProperties labProperties;

  public RouterTriageEngine(
      ToolLoopEngine toolLoopEngine, RouterProfile routerProfile, LabProperties labProperties) {
    this.toolLoopEngine = toolLoopEngine;
    this.routerProfile = routerProfile;
    this.labProperties = labProperties;
  }

  public ToolLoopResult route(
      String systemPrompt, String userPrompt, ToolCallback[] tools) {
    int maxOut = labProperties.routerMaxOutputTokens();
    ToolLoopLlmOptions llm =
        maxOut > 0
            ? ToolLoopLlmOptions.of(labProperties.leadModel(), maxOut)
            : ToolLoopLlmOptions.of(labProperties.leadModel(), 1024);
    ToolLoopRequest request =
        ToolLoopRequest.router(
            systemPrompt,
            userPrompt,
            tools,
            routerProfile.maxTurns(),
            labProperties.compactToolResultMaxChars(),
            labProperties.historyRollupEnabled(),
            llm);
    return toolLoopEngine.run(request);
  }
}