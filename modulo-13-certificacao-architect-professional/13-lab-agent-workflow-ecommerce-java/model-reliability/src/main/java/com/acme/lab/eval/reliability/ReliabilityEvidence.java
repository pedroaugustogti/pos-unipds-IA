package com.acme.lab.eval.reliability;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Evidências por dimensão (EnumMap em vez de {@code Map<String,String>} solto). */
public final class ReliabilityEvidence {

  private final EnumMap<ReliabilityDimension, String> lines = new EnumMap<>(ReliabilityDimension.class);

  public void put(ReliabilityDimension dimension, String text) {
    lines.put(dimension, text);
  }

  public Map<String, String> asJsonMap() {
    Map<String, String> out = new LinkedHashMap<>();
    lines.forEach((dim, value) -> out.put(dim.key(), value));
    return Collections.unmodifiableMap(out);
  }
}