package com.acme.lab.observability.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/** Preços e aliases em {@code classpath:/config/models.json}. */
@Component
public class ModelCatalog {

  private static final String MODELS_LOCATION = "classpath:/config/models.json";

  private final JsonNode pricingRoot;
  private final Map<String, String> aliases;

  @Autowired
  public ModelCatalog(ResourceLoader resourceLoader, ObjectMapper objectMapper) {
    JsonNode root = load(resourceLoader, objectMapper);
    this.pricingRoot = root.path("pricing");
    this.aliases = readAliases(root.path("aliases"), objectMapper);
  }

  ModelCatalog(JsonNode pricingRoot, Map<String, String> aliases) {
    this.pricingRoot = pricingRoot;
    this.aliases = aliases;
  }

  public JsonNode modelRates(String modelId) {
    String resolved = resolveModelId(modelId);
    if (resolved == null) {
      return null;
    }
    JsonNode models = pricingRoot.path("models");
    if (models.has(resolved)) {
      return models.get(resolved);
    }
    Iterator<String> names = models.fieldNames();
    while (names.hasNext()) {
      String key = names.next();
      if (resolved.startsWith(key)) {
        return models.get(key);
      }
    }
    return null;
  }

  String resolveModelId(String model) {
    if (model == null || model.isBlank()) {
      return null;
    }
    String id = model.trim();
    String alias = aliases.get(id);
    if (alias != null) {
      id = alias;
    }
    JsonNode models = pricingRoot.path("models");
    if (models.has(id)) {
      return id;
    }
    Iterator<String> names = models.fieldNames();
    String best = null;
    while (names.hasNext()) {
      String key = names.next();
      if (id.startsWith(key) && (best == null || key.length() > best.length())) {
        best = key;
      }
    }
    return best;
  }

  private static JsonNode load(ResourceLoader resourceLoader, ObjectMapper objectMapper) {
    Resource resource = resourceLoader.getResource(MODELS_LOCATION);
    try {
      if (!resource.exists()) {
        throw new IllegalStateException("models.json ausente: " + MODELS_LOCATION);
      }
      try (InputStream in = resource.getInputStream()) {
        return objectMapper.readTree(in);
      }
    } catch (IOException e) {
      throw new IllegalStateException("falha ao ler models.json: " + MODELS_LOCATION, e);
    }
  }

  private static Map<String, String> readAliases(JsonNode node, ObjectMapper objectMapper) {
    if (node == null || node.isMissingNode()) {
      return Map.of();
    }
    return objectMapper.convertValue(
        node,
        objectMapper
            .getTypeFactory()
            .constructMapType(Map.class, String.class, String.class));
  }
}