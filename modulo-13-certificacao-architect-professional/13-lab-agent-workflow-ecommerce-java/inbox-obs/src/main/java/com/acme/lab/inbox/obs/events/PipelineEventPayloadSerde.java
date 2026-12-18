package com.acme.lab.inbox.obs.events;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;

public final class PipelineEventPayloadSerde {

  private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE =
      new TypeReference<>() {};

  private PipelineEventPayloadSerde() {}

  public static Map<String, Object> toMap(PipelineEventPayload payload, ObjectMapper objectMapper) {
    if (payload instanceof PipelineEventPayload.Empty) {
      return Map.of();
    }
    return objectMapper.convertValue(payload, MAP_TYPE);
  }
}