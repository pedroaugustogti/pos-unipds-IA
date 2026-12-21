package com.acme.lab.inbox.obs.events;

import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

public final class PipelineEventPayloadSerde {

  private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE =
      new TypeReference<>() {};

  private PipelineEventPayloadSerde() {}

  public static Map<String, Object> toMap(PipelineEventPayload payload, JsonMapper jsonMapper) {
    if (payload instanceof PipelineEventPayload.Empty) {
      return Map.of();
    }
    return jsonMapper.convertValue(payload, MAP_TYPE);
  }
}