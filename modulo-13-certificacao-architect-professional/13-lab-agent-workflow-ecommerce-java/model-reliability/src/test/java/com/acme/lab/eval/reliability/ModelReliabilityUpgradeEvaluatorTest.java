package com.acme.lab.eval.reliability;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ModelReliabilityUpgradeEvaluatorTest {

  private final ModelReliabilityUpgradeEvaluator evaluator = new ModelReliabilityUpgradeEvaluator();
  private final ObjectMapper mapper = new ObjectMapper();

  @Test
  void recommendsUpgradeWhenExtractionPassRateBelowThreshold() throws Exception {
    var config =
        mapper.readTree(
            """
            {"upgradeWhen":{"windowCases":5,"thresholds":{"extraction_pass_rate":0.9}}}
            """);
    List<ModelReliabilityRecord> records = new ArrayList<>();
    records.add(recordWithExtraction(2));
    records.add(recordWithExtraction(0));
    records.add(recordWithExtraction(0));

    UpgradeEvaluation evaluation = evaluator.evaluate(records, config);
    assertTrue(evaluation.recommendUpgrade());
  }

  @Test
  void okWhenWindowMeetsThreshold() throws Exception {
    var config =
        mapper.readTree(
            """
            {"upgradeWhen":{"windowCases":5,"thresholds":{"extraction_pass_rate":0.9}}}
            """);
    List<ModelReliabilityRecord> records = new ArrayList<>();
    for (int i = 0; i < 5; i++) {
      records.add(recordWithExtraction(2));
    }

    UpgradeEvaluation evaluation = evaluator.evaluate(records, config);
    assertFalse(evaluation.recommendUpgrade());
  }

  private static ModelReliabilityRecord recordWithExtraction(int score) {
    DimensionScores scores =
        DimensionScores.builder().put(ReliabilityDimension.EXTRACTION, score).build();
    return new ModelReliabilityRecord(
        Instant.now(),
        "1",
        ReliabilityChannels.HARNESS_LEAD,
        "refund",
        "haiku",
        scores,
        Map.of(),
        score,
        "",
        true);
  }
}