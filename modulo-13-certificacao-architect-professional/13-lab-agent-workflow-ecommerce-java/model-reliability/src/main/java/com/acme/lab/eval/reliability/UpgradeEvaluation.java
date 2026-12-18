package com.acme.lab.eval.reliability;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;

public record UpgradeEvaluation(
    int windowSize,
    int windowTarget,
    Map<String, Double> metrics,
    JsonNode thresholds,
    boolean recommendUpgrade,
    List<String> breaches) {}