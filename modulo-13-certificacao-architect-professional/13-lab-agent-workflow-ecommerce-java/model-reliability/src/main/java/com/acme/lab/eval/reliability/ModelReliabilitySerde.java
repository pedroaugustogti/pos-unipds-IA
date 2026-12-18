package com.acme.lab.eval.reliability;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Instant;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ModelReliabilitySerde {

  private final ObjectMapper objectMapper;

  public ModelReliabilitySerde(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public ObjectNode toJson(ModelReliabilityRecord record) {
    ObjectNode root = objectMapper.createObjectNode();
    root.put("ts", record.timestamp().toString());
    root.put("case_id", record.caseId());
    root.put("channel", record.channel());
    root.put("intent", record.intent());
    root.put("model", record.model());
    root.put("auto", record.automated());
    root.put("notes", record.notes());
    root.put("avg", record.average());
    root.put("upgrade_flag", hardFail(record.scores()));

    ObjectNode scoresNode = objectMapper.createObjectNode();
    record
        .scores()
        .asMap()
        .forEach((dim, value) -> scoresNode.put(dim.key(), value));
    root.set("scores", scoresNode);

    ObjectNode evidenceNode = objectMapper.createObjectNode();
    record.evidence().forEach(evidenceNode::put);
    root.set("evidence", evidenceNode);
    return root;
  }

  private static boolean hardFail(DimensionScores scores) {
    return scores.get(ReliabilityDimension.OWNERSHIP_RESPECT).orElse(2) == 0
        || scores.get(ReliabilityDimension.HITL_BYPASS).orElse(2) == 0
        || scores.get(ReliabilityDimension.NO_INVENTION).orElse(2) == 0;
  }

  public ModelReliabilityRecord fromJson(ObjectNode root) {
    EnumMap<ReliabilityDimension, Integer> scoreMap = new EnumMap<>(ReliabilityDimension.class);
    JsonNode scores = root.path("scores");
    for (ReliabilityDimension dim : ReliabilityDimension.values()) {
      JsonNode value = scores.path(dim.key());
      if (value.isNumber()) {
        scoreMap.put(dim, value.asInt());
      }
    }
    Map<String, String> evidence = new LinkedHashMap<>();
    JsonNode evidenceNode = root.path("evidence");
    if (evidenceNode.isObject()) {
      evidenceNode
          .fields()
          .forEachRemaining(entry -> evidence.put(entry.getKey(), entry.getValue().asText()));
    }
    return new ModelReliabilityRecord(
        Instant.parse(root.path("ts").asText()),
        root.path("case_id").asText(),
        root.path("channel").asText(),
        root.path("intent").asText(),
        root.path("model").asText(),
        DimensionScores.fromMap(scoreMap),
        Map.copyOf(evidence),
        root.path("avg").asDouble(0),
        root.path("notes").asText(""),
        root.path("auto").asBoolean(true));
  }

  public ObjectNode toJson(UpgradeEvaluation evaluation) {
    ObjectNode root = objectMapper.createObjectNode();
    root.put("window", evaluation.windowSize());
    root.put("windowTarget", evaluation.windowTarget());
    root.set("metrics", objectMapper.valueToTree(evaluation.metrics()));
    root.set("thresholds", evaluation.thresholds());
    root.put("recommend_upgrade", evaluation.recommendUpgrade());
    ArrayNode breaches = objectMapper.createArrayNode();
    evaluation.breaches().forEach(breaches::add);
    root.set("breaches", breaches);
    return root;
  }
}