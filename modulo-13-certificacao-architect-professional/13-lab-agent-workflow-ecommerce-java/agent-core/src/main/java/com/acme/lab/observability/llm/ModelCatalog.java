package com.acme.lab.observability.llm;

import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Preços e aliases em {@code lab/config/models.json} (node-lab-root). */
@Component
public class ModelCatalog {

  private static final Logger log = LoggerFactory.getLogger(ModelCatalog.class);

  private final JsonNode pricingRoot;
  private final Map<String, String> aliases;

  @Autowired
  public ModelCatalog(LabProperties labProperties, ObjectMapper objectMapper) {
    Path path = Path.of(labProperties.nodeLabRoot(), "config", "models.json");
    JsonNode root = load(path, objectMapper);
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

  private static JsonNode load(Path path, ObjectMapper objectMapper) {
    try {
      if (!Files.isRegularFile(path)) {
        throw new IllegalStateException("models.json ausente: " + path);
      }
      return objectMapper.readTree(Files.readString(path));
    } catch (IOException e) {
      throw new IllegalStateException("falha ao ler models.json: " + path, e);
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