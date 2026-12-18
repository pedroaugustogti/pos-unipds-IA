package com.acme.lab.agent;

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

  public ToolLoopEngine.LoopResult route(
      String systemPrompt, String userPrompt, ToolCallback[] tools) {
    ToolLoopRequest request =
        ToolLoopRequest.router(
            systemPrompt,
            userPrompt,
            tools,
            routerProfile.maxTurns(),
            labProperties.compactToolResultMaxChars(),
            labProperties.historyRollupEnabled());
    return toolLoopEngine.run(request);
  }
}