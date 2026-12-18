package com.acme.lab.observability.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CostEstimatorTest {

  private CostEstimator estimator;

  @BeforeEach
  void setUp() throws Exception {
    ObjectMapper om = new ObjectMapper();
    ObjectNode pricing = om.createObjectNode();
    ObjectNode models = pricing.putObject("models");
    ObjectNode haiku = models.putObject("claude-haiku-5-5");
    haiku.put("input", 0.1);
    haiku.put("output", 0.5);
    haiku.put("cache_read", 0.01);
    haiku.put("cache_write_5m", 0.125);
    ObjectNode over = haiku.putObject("over_threshold");
    over.put("prompt_tokens_gt", 100_000);
    over.put("input", 0.5);
    over.put("output", 2.5);
    over.put("cache_read", 0.05);
    over.put("cache_write_5m", 0.625);
    ObjectNode root = om.createObjectNode();
    root.set("pricing", pricing);
    root.set("aliases", om.valueToTree(Map.of("haiku", "claude-haiku-5-5")));
    ModelCatalog catalog = new ModelCatalog(root.path("pricing"), Map.of("haiku", "claude-haiku-5-5"));
    estimator = new CostEstimator(catalog);
  }

  @Test
  void standardTierHaiku() {
    var cost =
        estimator.turnCost(
            "claude-haiku-5-5", new CostEstimator.UsageSnapshot(100_000, 0, 0, 0));
    assertEquals(0.01, cost.costUsd());
    assertEquals("standard", cost.tier());
  }

  @Test
  void overThresholdUsesCacheInPromptSize() {
    var cost =
        estimator.turnCost(
            "claude-haiku-5-5",
            new CostEstimator.UsageSnapshot(50_000, 0, 60_000, 0));
    assertEquals("over_threshold", cost.tier());
    double expected = 50_000 * 0.5 / 1_000_000 + 60_000 * 0.05 / 1_000_000;
    assertEquals(Math.round(expected * 1e8) / 1e8, cost.costUsd());
  }

  @Test
  void unknownModelCostNull() {
    var cost =
        estimator.turnCost(
            "modelo-inexistente", new CostEstimator.UsageSnapshot(10, 0, 0, 0));
    assertNull(cost.costUsd());
  }
}