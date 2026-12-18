package com.acme.lab.eval.reliability;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** Pontuações 0–2 por dimensão. */
public final class DimensionScores {

  private final Map<ReliabilityDimension, Integer> values;

  private DimensionScores(Map<ReliabilityDimension, Integer> values) {
    this.values = Collections.unmodifiableMap(new EnumMap<>(values));
  }

  public static DimensionScores empty() {
    return new DimensionScores(new EnumMap<>(ReliabilityDimension.class));
  }

  public static DimensionScores fromMap(Map<ReliabilityDimension, Integer> source) {
    return new DimensionScores(new EnumMap<>(source));
  }

  public static Builder builder() {
    return new Builder();
  }

  public Optional<Integer> get(ReliabilityDimension dimension) {
    return Optional.ofNullable(values.get(dimension));
  }

  public Map<ReliabilityDimension, Integer> asMap() {
    return values;
  }

  public double average() {
    if (values.isEmpty()) {
      return 0;
    }
    int sum = 0;
    for (Integer score : values.values()) {
      if (score != null) {
        sum += score;
      }
    }
    return (double) sum / values.size();
  }

  public static final class Builder {
    private final EnumMap<ReliabilityDimension, Integer> map =
        new EnumMap<>(ReliabilityDimension.class);

    public Builder put(ReliabilityDimension dimension, int score) {
      map.put(dimension, score);
      return this;
    }

    public DimensionScores build() {
      return new DimensionScores(map);
    }
  }
}