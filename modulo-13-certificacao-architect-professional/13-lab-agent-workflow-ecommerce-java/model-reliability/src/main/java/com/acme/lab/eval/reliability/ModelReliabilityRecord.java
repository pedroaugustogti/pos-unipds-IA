package com.acme.lab.eval.reliability;

import java.time.Instant;
import java.util.Map;

public record ModelReliabilityRecord(
    Instant timestamp,
    String caseId,
    String channel,
    String intent,
    String model,
    DimensionScores scores,
    Map<String, String> evidence,
    double average,
    String notes,
    boolean automated) {}