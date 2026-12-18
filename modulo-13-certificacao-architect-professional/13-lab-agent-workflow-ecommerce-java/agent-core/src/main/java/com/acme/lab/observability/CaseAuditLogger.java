package com.acme.lab.observability;

import com.acme.lab.config.LabProperties;
import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.hitl.RefundRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class CaseAuditLogger {

  private final LabProperties labProperties;
  private final ObjectMapper objectMapper;
  private String traceId;
  private String caseId;

  public CaseAuditLogger(LabProperties labProperties, ObjectMapper objectMapper) {
    this.labProperties = labProperties;
    this.objectMapper = objectMapper;
  }

  public void startCase(String caseId) {
    this.caseId = caseId;
    this.traceId = UUID.randomUUID().toString().replace("-", "");
    append("info", "intake", Map.of("case_id", caseId));
  }

  public String traceId() {
    return traceId;
  }

  public void policyGate(String tool, RefundRequest req, RefundGateService.GateDecision decision) {
    append(
        "info",
        "policy_gate",
        Map.of(
            "tool",
            tool,
            "order_id",
            req.orderId(),
            "amount_cents",
            req.amountCents(),
            "can_execute",
            decision.wouldExecute(),
            "reason_code",
            decision.reasonCode()));
  }

  public void preTool(String tool) {
    append("info", "PreToolUse", Map.of("tool", tool));
  }

  public void postTool(String tool) {
    append("info", "PostToolUse", Map.of("tool", tool));
  }

  public void caseEnd(Map<String, Object> attrs) {
    append("info", "case_end", attrs);
  }

  private void append(String level, String phase, Map<String, Object> attrs) {
    Map<String, Object> entry = new LinkedHashMap<>();
    entry.put("ts", Instant.now().toString());
    entry.put("level", level);
    entry.put("service", "sdk-runner");
    entry.put("phase", phase);
    entry.put("trace_id", traceId);
    entry.put("case_id", caseId);
    entry.putAll(LogRedactor.redactMap(attrs));
    try {
      Path dir = Path.of(labProperties.nodeLabRoot(), "data", "audit");
      Files.createDirectories(dir);
      Path file = dir.resolve("sdk-runner.jsonl");
      String line = objectMapper.writeValueAsString(entry) + System.lineSeparator();
      Files.writeString(file, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
      if ("PreToolUse".equals(phase) || "PostToolUse".equals(phase)) {
        Path hooks = dir.resolve("sdk-hooks.jsonl");
        Files.writeString(hooks, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
      }
    } catch (IOException ignored) {
      // audit best-effort
    }
  }
}