package com.acme.lab.eval;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.file.Path;
import java.time.Instant;

final class HarnessResultAccumulator {

  private final ObjectMapper objectMapper;
  private final ArrayNode runs;
  private int passed;
  private long inputTokens;
  private long outputTokens;
  private long cacheReadTokens;
  private long cacheCreateTokens;
  private double costUsd;
  private boolean hasCost;

  HarnessResultAccumulator(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
    this.runs = objectMapper.createArrayNode();
  }

  void addRun(
      String orderId,
      int run,
      AccuracyScorer.ScoreResult score,
      Path reportPath,
      JsonNode report) {
    JsonNode usageTotal = report.path("metrics").path("usage_total");
    inputTokens += usageTotal.path("input_tokens").asLong(0);
    outputTokens += usageTotal.path("output_tokens").asLong(0);
    cacheReadTokens += usageTotal.path("cache_read_input_tokens").asLong(0);
    cacheCreateTokens += usageTotal.path("cache_creation_input_tokens").asLong(0);
    if (report.path("metrics").hasNonNull("cost_usd_estimated")) {
      costUsd += report.path("metrics").path("cost_usd_estimated").asDouble(0);
      hasCost = true;
    }
    if (score.pass()) {
      passed++;
    }
    ObjectNode row = objectMapper.createObjectNode();
    row.put("caseId", orderId);
    row.put("run", run);
    row.put("pass", score.pass());
    row.set("checks", objectMapper.valueToTree(score.checks()));
    row.put("report", reportPath.toString());
    runs.add(row);
  }

  ObjectNode toSummaryJson() {
    ObjectNode summary = objectMapper.createObjectNode();
    summary.put("started_at", Instant.now().toString());
    summary.put("total", runs.size());
    summary.put("passed", passed);
    summary.put("rate", runs.isEmpty() ? 0 : (double) passed / runs.size());
    ObjectNode tokensTotal = objectMapper.createObjectNode();
    tokensTotal.put("input_tokens", inputTokens);
    tokensTotal.put("output_tokens", outputTokens);
    tokensTotal.put("cache_read_input_tokens", cacheReadTokens);
    tokensTotal.put("cache_creation_input_tokens", cacheCreateTokens);
    summary.set("tokens_total", tokensTotal);
    if (hasCost) {
      summary.put("cost_usd_estimated", Math.round(costUsd * 1e8) / 1e8);
    }
    summary.set("runs", runs);
    return summary;
  }
}