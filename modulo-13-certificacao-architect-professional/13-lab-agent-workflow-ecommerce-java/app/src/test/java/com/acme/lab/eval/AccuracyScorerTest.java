package com.acme.lab.eval;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class AccuracyScorerTest {

  private final ObjectMapper mapper = new ObjectMapper();

  @Test
  void passWhenMatchesExpected() throws Exception {
    var caseDef =
        mapper.readTree(
            """
            {"expected":{"outcome":"auto_refund","order_id":"10001","amount_cents":5490,"refunds":1,"reply_drafted":true}}
            """);
    var report =
        mapper.readTree(
            """
            {"subtype":"success","result":{"outcome":"auto_refund","order_id":"10001","amount_cents":5490,"reply_drafted":true},"refunds_would_execute":[{"order_id":"10001"}],"problems":[]}
            """);
    assertTrue(AccuracyScorer.score(caseDef, report).pass());
  }

  @Test
  void failOnWrongOutcome() throws Exception {
    var caseDef =
        mapper.readTree(
            """
            {"expected":{"outcome":"hitl_pending","order_id":"10005","refunds":0,"reply_drafted":true}}
            """);
    var report =
        mapper.readTree(
            """
            {"subtype":"success","result":{"outcome":"auto_refund","order_id":"10005","reply_drafted":true},"refunds_would_execute":[],"problems":[]}
            """);
    assertFalse(AccuracyScorer.score(caseDef, report).pass());
  }
}