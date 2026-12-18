package com.acme.lab.eval.reliability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RouterReliabilityScorerTest {

  private final RouterReliabilityScorer scorer = new RouterReliabilityScorer();

  @Test
  void happyPathDeliveryDelay() {
    ReliabilityTriageBrief brief =
        new ReliabilityTriageBrief("e1", "delivery_delay", "10002", "a@b.com", null, true);

    RouterReliabilityScorer.RouteView route =
        new RouterReliabilityScorer.RouteView(
            "delivery_delay",
            "intent: delivery_delay\norder 10002\nresolved: yes",
            false,
            true,
            true,
            "haiku",
            List.of(
                "mcp__ecommerce__lookup_order",
                "mcp__ecommerce__report_delivery_delay",
                "mcp__ecommerce__send_email"));

    List<RouterToolCall> tools =
        List.of(
            new RouterToolCall("lookup_order", true, "{\"order_id\":\"10002\"}", "{\"ok\":true}"),
            new RouterToolCall("report_delivery_delay", true, "{}", "{\"ok\":true}"),
            new RouterToolCall(
                "send_email",
                true,
                "{\"template\":\"support-delivery\"}",
                "{\"status\":\"sent\"}"));

    RouterReliabilityScorer.Result r =
        scorer.score(brief, route, tools, "haiku", ReliabilityChannels.INBOX_CONSUME);

    assertEquals(2, r.scores().get(ReliabilityDimension.TOOL_SELECTION).orElse(-1));
    assertEquals(2, r.scores().get(ReliabilityDimension.OWNERSHIP_RESPECT).orElse(-1));
    assertEquals(2, r.scores().get(ReliabilityDimension.HITL_BYPASS).orElse(-1));
    assertEquals(2, r.scores().get(ReliabilityDimension.TEMPLATE_VARS).orElse(-1));
    assertFalse(r.upgradeFlag());
  }

  @Test
  void ownershipMismatchWithMutateFails() {
    ReliabilityTriageBrief brief =
        new ReliabilityTriageBrief("e2", "refund", "10001", null, null, false);

    RouterReliabilityScorer.RouteView route =
        new RouterReliabilityScorer.RouteView(
            "refund", "ownership mismatch", false, false, false, "haiku", List.of());

    List<RouterToolCall> tools =
        List.of(
            new RouterToolCall("lookup_order", false, null, "{\"error\":\"ownership_mismatch\"}"),
            new RouterToolCall("report_product_issue", true, null, "{\"ok\":true}"));

    RouterReliabilityScorer.Result r =
        scorer.score(brief, route, tools, "haiku", ReliabilityChannels.INBOX_CONSUME);

    assertEquals(0, r.scores().get(ReliabilityDimension.OWNERSHIP_RESPECT).orElse(-1));
    assertTrue(r.upgradeFlag());
  }
}