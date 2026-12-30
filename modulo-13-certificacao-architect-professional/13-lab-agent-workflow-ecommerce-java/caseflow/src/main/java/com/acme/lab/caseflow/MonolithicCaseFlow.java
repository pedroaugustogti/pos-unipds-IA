package com.acme.lab.caseflow;

import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.hooks.model.ToolInvocationTrace;
import com.acme.lab.policy.AgentRole;
import com.acme.lab.policy.ToolCallbackFactory;
import java.io.IOException;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

@Service
public class MonolithicCaseFlow {

  private static final Logger log = LoggerFactory.getLogger(MonolithicCaseFlow.class);

  private final LeadToolLoop leadToolLoop;
  private final ToolCallbackFactory toolCallbackFactory;
  private final CasePromptBuilder promptBuilder;

  public MonolithicCaseFlow(
      LeadToolLoop leadToolLoop,
      ToolCallbackFactory toolCallbackFactory,
      CasePromptBuilder promptBuilder) {
    this.leadToolLoop = leadToolLoop;
    this.toolCallbackFactory = toolCallbackFactory;
    this.promptBuilder = promptBuilder;
  }

  public AgentLoopResult run(
      Path emlPath, ToolCallback[] rawTools, java.util.List<RefundGateService.GateEvent> gateEvents)
      throws IOException {
    log.info("case_flow mode=monolithic eml={}", emlPath.getFileName());
    String prompt = promptBuilder.monolithicLeadPrompt(emlPath.toString());
    ToolInvocationTrace trace = ToolInvocationTrace.enabled();
    String claimant = ClaimantEmail.fromMime(java.nio.file.Files.readString(emlPath));
    ToolCallback[] tools =
        toolCallbackFactory.forRole(
            AgentRole.LEAD,
            rawTools,
            ToolExecutionContext.forLead(gateEvents, trace).withClaimantEmail(claimant));
    return leadToolLoop.run(prompt, tools).withToolInvocations(trace.snapshot());
  }
}