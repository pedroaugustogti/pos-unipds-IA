package com.acme.lab.caseflow;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.acme.lab.hooks.model.ToolInvocationRecord;
import com.acme.lab.observability.llm.UsageTotals;
import java.util.List;
import org.junit.jupiter.api.Test;

class AgentLoopResultTest {

  @Test
  void mergePhasesConcatenatesToolTraces() {
    AgentLoopResult lookup =
        phase(
            List.of(new ToolInvocationRecord("lookup_order", true, "{}", "ok")),
            "success");
    AgentLoopResult payment =
        phase(
            List.of(new ToolInvocationRecord("verify_payment", true, "{}", "ok")),
            "success");
    AgentLoopResult lead =
        phase(
            List.of(new ToolInvocationRecord("send_email", true, "{}", "ok")),
            "success");

    AgentLoopResult merged = AgentLoopResult.mergePhases(lead, lookup, payment);

    assertEquals(3, merged.toolInvocations().size());
    assertEquals("lookup_order", merged.toolInvocations().get(0).name());
    assertEquals("verify_payment", merged.toolInvocations().get(1).name());
    assertEquals("send_email", merged.toolInvocations().get(2).name());
  }

  private static AgentLoopResult phase(List<ToolInvocationRecord> tools, String subtype) {
    return new AgentLoopResult(
        "text", subtype, null, 1, List.of(), List.of(), UsageTotals.fromTurns(List.of()), tools);
  }
}