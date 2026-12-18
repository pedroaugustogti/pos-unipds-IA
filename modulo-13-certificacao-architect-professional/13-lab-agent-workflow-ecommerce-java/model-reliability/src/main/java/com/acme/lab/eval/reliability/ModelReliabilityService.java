package com.acme.lab.eval.reliability;

import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ModelReliabilityService {

  private static final Logger log = LoggerFactory.getLogger(ModelReliabilityService.class);

  private final LabProperties labProperties;
  private final ModelReliabilityStore store;
  private final ObjectMapper objectMapper;
  private final ModelReliabilityUpgradeEvaluator upgradeEvaluator;
  private final ModelReliabilitySerde serde;
  private final RouterReliabilityScorer routerScorer;

  public ModelReliabilityService(
      LabProperties labProperties,
      ModelReliabilityStore store,
      ObjectMapper objectMapper,
      ModelReliabilityUpgradeEvaluator upgradeEvaluator,
      ModelReliabilitySerde serde,
      RouterReliabilityScorer routerScorer) {
    this.labProperties = labProperties;
    this.store = store;
    this.objectMapper = objectMapper;
    this.upgradeEvaluator = upgradeEvaluator;
    this.serde = serde;
    this.routerScorer = routerScorer;
  }

  public void append(ModelReliabilityRecord record) throws Exception {
    store.append(labProperties.nodeLabRoot(), record);
  }

  public RouterReliabilityScorer.Result recordRouterConsume(
      ReliabilityTriageBrief brief,
      RouterReliabilityScorer.RouteView route,
      List<RouterToolCall> tools,
      String modelFallback)
      throws Exception {
    RouterReliabilityScorer.Result scored =
        routerScorer.score(
            brief, route, tools, modelFallback, ReliabilityChannels.INBOX_CONSUME);
    store.append(labProperties.nodeLabRoot(), scored.toRecord());
    try {
      ObjectNode summary = evaluateAndPersistSummary();
      log.info(
          "model_reliability_scored case_id={} avg={} upgrade_flag={} recommend_upgrade={}",
          scored.caseId(),
          scored.average(),
          scored.upgradeFlag(),
          summary.path("recommend_upgrade").asBoolean(false));
    } catch (Exception e) {
      log.warn("model_reliability_summary_failed case_id={}", scored.caseId(), e);
    }
    return scored;
  }

  public RouterReliabilityScorer.Result recordInboxLead(
      ReliabilityTriageBrief brief,
      RouterReliabilityScorer.RouteView route,
      List<RouterToolCall> tools,
      String modelFallback)
      throws Exception {
    RouterReliabilityScorer.Result scored =
        routerScorer.score(brief, route, tools, modelFallback, ReliabilityChannels.INBOX_LEAD);
    store.append(labProperties.nodeLabRoot(), scored.toRecord());
    return scored;
  }

  public ObjectNode evaluateAndPersistSummary() throws Exception {
    java.nio.file.Path configPath =
        java.nio.file.Path.of(labProperties.nodeLabRoot(), "config", "model-reliability.json");
    JsonNode config = objectMapper.readTree(configPath.toFile());
    UpgradeEvaluation evaluation =
        upgradeEvaluator.evaluate(store.readAll(labProperties.nodeLabRoot()), config);
    ObjectNode summary = serde.toJson(evaluation);
    store.writeSummary(labProperties.nodeLabRoot(), summary);
    log.info(
        "model_reliability window={} recommend_upgrade={}",
        evaluation.windowSize(),
        evaluation.recommendUpgrade());
    return summary;
  }
}