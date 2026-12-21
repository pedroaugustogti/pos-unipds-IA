package com.acme.lab.agent;

import com.acme.lab.agent.toolloop.ToolLoopCoordinator;
import com.acme.lab.agent.toolloop.model.ToolLoopResult;
import org.springframework.stereotype.Service;

/** Facade do loop LLM → tools (implementação em {@code com.acme.lab.agent.toolloop}). */
@Service
public class ToolLoopEngine {

  private final ToolLoopCoordinator coordinator;

  public ToolLoopEngine(ToolLoopCoordinator coordinator) {
    this.coordinator = coordinator;
  }

  public ToolLoopResult run(ToolLoopRequest request) {
    return coordinator.run(request);
  }
}