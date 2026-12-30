package com.acme.lab.caseflow;

import com.acme.lab.config.LabProperties;
import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.observability.CaseAuditLogger;
import com.acme.lab.observability.LabMdc;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

@Service
public class CaseRunner {

  private static final Logger log = LoggerFactory.getLogger(CaseRunner.class);

  private final LeadResultParser leadResultParser;
  private final LabProperties labProperties;
  private final Optional<SyncMcpToolCallbackProvider> mcpTools;
  private final CaseAuditLogger caseAuditLogger;
  private final MonolithicCaseFlow monolithicCaseFlow;
  private final CaseOrchestrator caseOrchestrator;

  public CaseRunner(
      LeadResultParser leadResultParser,
      LabProperties labProperties,
      Optional<SyncMcpToolCallbackProvider> mcpTools,
      CaseAuditLogger caseAuditLogger,
      MonolithicCaseFlow monolithicCaseFlow,
      CaseOrchestrator caseOrchestrator) {
    this.leadResultParser = leadResultParser;
    this.labProperties = labProperties;
    this.mcpTools = mcpTools;
    this.caseAuditLogger = caseAuditLogger;
    this.monolithicCaseFlow = monolithicCaseFlow;
    this.caseOrchestrator = caseOrchestrator;
  }

  public CaseRunReport run(Path emlPath) throws IOException {
    return run(emlPath, CaseRunOptions.defaults());
  }

  public CaseRunReport run(Path emlPath, CaseRunOptions options) throws IOException {
    long started = System.currentTimeMillis();
    String caseId = emlPath.getFileName().toString();
    caseAuditLogger.startCase(caseId);
    LabMdc.startCase(caseId, caseAuditLogger.traceId());

    try {
      ToolCallback[] rawTools = resolveRawTools();
      List<RefundGateService.GateEvent> gateEvents = new ArrayList<>();

      if (labProperties.harnessDryRun()) {
        log.info("case_runner harness_dry_run=true (refund bloqueado no gate)");
      }

      CaseExecutionMode mode = resolveMode(options);
      log.info("case_runner start mode={} eml={}", mode, caseId);

      AgentLoopResult loop =
          mode == CaseExecutionMode.ORCHESTRATED
              ? caseOrchestrator.run(emlPath, rawTools, gateEvents)
              : monolithicCaseFlow.run(emlPath, rawTools, gateEvents, options.emailId());

      return buildReport(emlPath, started, loop, gateEvents);
    } finally {
      LabMdc.clear();
    }
  }

  public CaseRunReport runMimeContent(String mimeContent, String labelForLog) throws IOException {
    if (mimeContent == null || mimeContent.isBlank()) {
      throw new IllegalArgumentException("empty mime content for " + labelForLog);
    }
    Path temp = Files.createTempFile("inbox-", ".eml");
    try {
      Files.writeString(temp, mimeContent, StandardCharsets.UTF_8);
      return run(temp, CaseRunOptions.defaults().withEmailId(labelForLog));
    } finally {
      Files.deleteIfExists(temp);
    }
  }

  private CaseExecutionMode resolveMode(CaseRunOptions options) {
    if (options.orchestrated() || labProperties.orchestratedCase()) {
      return CaseExecutionMode.ORCHESTRATED;
    }
    return CaseExecutionMode.MONOLITHIC;
  }

  private CaseRunReport buildReport(
      Path emlPath,
      long started,
      AgentLoopResult loop,
      List<RefundGateService.GateEvent> gateEvents) {
    String finalText = loop.finalText();
    LeadResult parsed = leadResultParser.parse(finalText);

    List<String> problems = new ArrayList<>(loop.problems());
    if (parsed == null) {
      problems.add("bloco JSON final ausente ou inválido");
    }
    if (!"success".equals(loop.subtype()) && !"partial".equals(loop.subtype())) {
      problems.add("loop subtype=" + loop.subtype());
    }

    log.info(
        "case_runner end eml={} outcome={} subtype={} toolRounds={} problems={}",
        emlPath.getFileName(),
        parsed != null ? parsed.outcome() : null,
        loop.subtype(),
        loop.toolRounds(),
        problems.size());

    return new CaseRunReport(
        emlPath,
        parsed,
        finalText,
        loop.subtype(),
        loop.stopReason(),
        gateEvents,
        problems,
        System.currentTimeMillis() - started,
        caseAuditLogger.traceId(),
        loop.turnUsage(),
        loop.usageTotals(),
        loop.toolInvocations());
  }

  private ToolCallback[] resolveRawTools() {
    ToolCallback[] raw =
        mcpTools
            .map(SyncMcpToolCallbackProvider::getToolCallbacks)
            .orElseGet(() -> new ToolCallback[0]);
    if (raw.length == 0) {
      log.warn("case_runner mcp_tools=0 (suba lab-ecommerce-mcp-server HTTP e profile mcp-remote)");
    }
    return raw;
  }
}