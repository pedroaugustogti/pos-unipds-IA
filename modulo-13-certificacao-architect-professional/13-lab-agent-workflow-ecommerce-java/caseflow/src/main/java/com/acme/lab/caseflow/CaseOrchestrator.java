package com.acme.lab.caseflow;

import com.acme.lab.agent.SubagentDefinition;
import com.acme.lab.agent.SubagentRunner;
import com.acme.lab.agent.SubagentRunner.SubagentResult;
import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.hooks.model.ToolInvocationTrace;
import com.acme.lab.observability.LabMdc;
import com.acme.lab.policy.AgentRole;
import com.acme.lab.policy.ToolCallbackFactory;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

@Service
public class CaseOrchestrator {

  private static final Logger log = LoggerFactory.getLogger(CaseOrchestrator.class);

  private final SubagentRunner subagentRunner;
  private final LeadToolLoop leadToolLoop;
  private final ToolCallbackFactory toolCallbackFactory;
  private final CasePromptBuilder promptBuilder;

  public CaseOrchestrator(
      SubagentRunner subagentRunner,
      LeadToolLoop leadToolLoop,
      ToolCallbackFactory toolCallbackFactory,
      CasePromptBuilder promptBuilder) {
    this.subagentRunner = subagentRunner;
    this.leadToolLoop = leadToolLoop;
    this.toolCallbackFactory = toolCallbackFactory;
    this.promptBuilder = promptBuilder;
  }

  public AgentLoopResult run(
      Path emlPath, ToolCallback[] rawTools, List<RefundGateService.GateEvent> gateEvents)
      throws IOException {
    String normalized = emlPath.toString().replace("\\", "/");
    log.info("case_flow mode=orchestrated eml={}", emlPath.getFileName());

    String brief = promptBuilder.subagentBrief(normalized);
    CompletableFuture<SubagentResult> lookup =
        CompletableFuture.supplyAsync(
            () -> runSubagent(SubagentDefinition.CUSTOMER_LOOKUP, brief, rawTools));
    CompletableFuture<SubagentResult> payment =
        CompletableFuture.supplyAsync(
            () -> runSubagent(SubagentDefinition.PAYMENT_CHECK, brief, rawTools));

    SubagentResult lookupResult = lookup.join();
    SubagentResult paymentResult = payment.join();
    log.info(
        "case_flow subagents_done lookupSubtype={} paymentSubtype={}",
        lookupResult.subtype(),
        paymentResult.subtype());

    String leadPrompt =
        promptBuilder.orchestratedLeadPrompt(
            normalized, lookupResult.summary(), paymentResult.summary());
    ToolInvocationTrace leadTrace = ToolInvocationTrace.enabled();
    ToolCallback[] leadTools =
        toolCallbackFactory.forRole(
            AgentRole.LEAD, rawTools, ToolExecutionContext.forLead(gateEvents, leadTrace));

    LabMdc.channel("lead");
    AgentLoopResult leadResult =
        leadToolLoop.run(leadPrompt, leadTools).withToolInvocations(leadTrace.snapshot());

    return AgentLoopResult.mergePhases(
        leadResult,
        AgentLoopResult.from(lookupResult),
        AgentLoopResult.from(paymentResult));
  }

  private SubagentResult runSubagent(
      SubagentDefinition definition, String userBrief, ToolCallback[] rawTools) {
    LabMdc.channel(definition.channel());
    try {
      return subagentRunner.run(definition, userBrief, rawTools);
    } catch (IOException e) {
      throw new IllegalStateException("subagent prompt load failed: " + definition.name(), e);
    }
  }
}