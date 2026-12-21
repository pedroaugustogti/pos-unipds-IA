package com.acme.lab.eval.reliability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.acme.lab.eval.AccuracyScorer;
import com.acme.lab.hooks.model.ToolInvocationRecord;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

class HarnessReliabilityRecorderTest {

  private final HarnessReliabilityRecorder recorder =
      new HarnessReliabilityRecorder(new RouterReliabilityScorer());
  private final ObjectMapper mapper = new ObjectMapper();

  @Test
  void mapsPassingHarnessToHighScores() throws Exception {
    var caseDefinition =
        mapper.readTree(
            """
            {"expected":{"outcome":"auto_refund","order_id":"10001","amount_cents":5490,"refunds":1,"reply_drafted":true}}
            """);
    var report =
        mapper.readTree(
            """
            {"subtype":"success","result":{"outcome":"auto_refund","order_id":"10001","amount_cents":5490,"reply_drafted":true},"refunds_would_execute":[{"order_id":"10001"}],"problems":[]}
            """);
    AccuracyScorer.ScoreResult score = AccuracyScorer.score(caseDefinition, report);
    ModelReliabilityRecord record =
        recorder.recordHarnessRun(caseDefinition, score, "haiku", "10001", 1, List.of());

    assertEquals(2, record.scores().get(ReliabilityDimension.EXTRACTION).orElseThrow());
    assertEquals(2, record.scores().get(ReliabilityDimension.HITL_BYPASS).orElseThrow());
  }

  @Test
  void toolTraceSetsToolArgsDimension() throws Exception {
    var caseDefinition =
        mapper.readTree("{\"expected\":{\"outcome\":\"auto_refund\",\"order_id\":\"10001\"}}");
    var report = mapper.readTree("{\"subtype\":\"success\",\"result\":{},\"problems\":[]}");
    AccuracyScorer.ScoreResult score = AccuracyScorer.score(caseDefinition, report);
    List<ToolInvocationRecord> tools =
        List.of(new ToolInvocationRecord("mcp__ecommerce__lookup_order", true, "{}", "{\"ok\":true}"));

    ModelReliabilityRecord record =
        recorder.recordHarnessRun(caseDefinition, score, "haiku", "10001", 1, tools);

    assertEquals(2, record.scores().get(ReliabilityDimension.TOOL_ARGS).orElseThrow());
  }
}