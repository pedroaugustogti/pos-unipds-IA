package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;

/** Adapter JSON ↔ domínio (Map só na borda JPA). */
public final class TriageDocumentSerde {

  private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE =
      new TypeReference<>() {};

  private TriageDocumentSerde() {}

  public static Map<String, Object> toMap(TriageDocument document, ObjectMapper objectMapper) {
    return objectMapper.convertValue(document, MAP_TYPE);
  }

  public static TriageDocument fromMap(Map<String, Object> map, ObjectMapper objectMapper) {
    return objectMapper.convertValue(map, TriageDocument.class);
  }
}