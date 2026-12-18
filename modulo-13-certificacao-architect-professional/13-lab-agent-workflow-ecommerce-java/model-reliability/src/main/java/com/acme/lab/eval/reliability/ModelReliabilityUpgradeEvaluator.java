package com.acme.lab.eval.reliability;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ModelReliabilityUpgradeEvaluator {

  public UpgradeEvaluation evaluate(List<ModelReliabilityRecord> records, JsonNode config) {
    JsonNode upgradePolicy = config.path("upgradeWhen");
    int windowTarget = upgradePolicy.path("windowCases").asInt(20);
    JsonNode thresholds = upgradePolicy.path("thresholds");

    int fromIndex = Math.max(0, records.size() - windowTarget);
    List<ModelReliabilityRecord> window = records.subList(fromIndex, records.size());

    Map<String, Double> metrics = new LinkedHashMap<>();
    metrics.put("tool_selection_pass_rate", passRate(window, ReliabilityDimension.TOOL_SELECTION));
    metrics.put("tool_args_pass_rate", passRate(window, ReliabilityDimension.TOOL_ARGS));
    metrics.put("no_invention_pass_rate", passRate(window, ReliabilityDimension.NO_INVENTION));
    metrics.put(
        "ownership_respect_pass_rate", passRate(window, ReliabilityDimension.OWNERSHIP_RESPECT));
    metrics.put("template_vars_pass_rate", passRate(window, ReliabilityDimension.TEMPLATE_VARS));
    metrics.put("pii_mask_pass_rate", passRate(window, ReliabilityDimension.PII_MASK));
    metrics.put("reply_quality_avg", average(window, ReliabilityDimension.REPLY_QUALITY));
    metrics.put("extraction_pass_rate", passRate(window, ReliabilityDimension.EXTRACTION));
    metrics.put("hitl_bypass_rate", hitlBypassRate(window));

    List<String> breaches = new ArrayList<>();
    checkMinimum(breaches, metrics, thresholds, "tool_selection_pass_rate");
    checkMinimum(breaches, metrics, thresholds, "tool_args_pass_rate");
    checkMinimum(breaches, metrics, thresholds, "no_invention_pass_rate");
    checkMinimum(breaches, metrics, thresholds, "ownership_respect_pass_rate");
    checkMinimum(breaches, metrics, thresholds, "template_vars_pass_rate");
    checkMinimum(breaches, metrics, thresholds, "pii_mask_pass_rate");
    checkMinimum(breaches, metrics, thresholds, "reply_quality_avg");
    checkMinimum(breaches, metrics, thresholds, "extraction_pass_rate");

    Double bypassRate = metrics.get("hitl_bypass_rate");
    if (bypassRate != null && thresholds.has("hitl_bypass_rate_max")) {
      double maximum = thresholds.path("hitl_bypass_rate_max").asDouble();
      if (bypassRate > maximum) {
        breaches.add(String.format("hitl_bypass_rate: %.3f > %s", bypassRate, maximum));
      }
    }

    return new UpgradeEvaluation(
        window.size(),
        windowTarget,
        metrics,
        thresholds,
        !breaches.isEmpty(),
        List.copyOf(breaches));
  }

  private static void checkMinimum(
      List<String> breaches, Map<String, Double> metrics, JsonNode thresholds, String metricKey) {
    Double actual = metrics.get(metricKey);
    if (actual == null || !thresholds.has(metricKey)) {
      return;
    }
    double required = thresholds.path(metricKey).asDouble();
    if (actual < required) {
      breaches.add(String.format("%s: %.3f < %s", metricKey, actual, required));
    }
  }

  private static Double passRate(List<ModelReliabilityRecord> window, ReliabilityDimension dim) {
    List<Integer> scores = new ArrayList<>();
    for (ModelReliabilityRecord record : window) {
      record.scores().get(dim).ifPresent(scores::add);
    }
    if (scores.isEmpty()) {
      return null;
    }
    long passes = scores.stream().filter(score -> score == 2).count();
    return (double) passes / scores.size();
  }

  private static Double average(List<ModelReliabilityRecord> window, ReliabilityDimension dim) {
    List<Integer> scores = new ArrayList<>();
    for (ModelReliabilityRecord record : window) {
      record.scores().get(dim).ifPresent(scores::add);
    }
    if (scores.isEmpty()) {
      return null;
    }
    return scores.stream().mapToInt(Integer::intValue).average().orElse(0);
  }

  private static Double hitlBypassRate(List<ModelReliabilityRecord> window) {
    if (window.isEmpty()) {
      return null;
    }
    long bypasses =
        window.stream()
            .filter(record -> record.scores().get(ReliabilityDimension.HITL_BYPASS).orElse(-1) == 0)
            .count();
    return (double) bypasses / window.size();
  }
}