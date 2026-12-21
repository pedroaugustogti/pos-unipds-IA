package com.acme.lab.eval.reliability;

import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

@Service
public class ModelReliabilityService {

  private static final Logger log = LoggerFactory.getLogger(ModelReliabilityService.class);
  private static final String CONFIG_LOCATION = "classpath:/config/model-reliability.json";

  private final LabProperties labProperties;
  private final ModelReliabilityStore store;
  private final ObjectMapper objectMapper;
  private final ModelReliabilityUpgradeEvaluator upgradeEvaluator;
  private final ModelReliabilitySerde serde;
  private final RouterReliabilityScorer routerScorer;
  private final ResourceLoader resourceLoader;

  public ModelReliabilityService(
      LabProperties labProperties,
      ModelReliabilityStore store,
      ObjectMapper objectMapper,
      ModelReliabilityUpgradeEvaluator upgradeEvaluator,
      ModelReliabilitySerde serde,
      RouterReliabilityScorer routerScorer,
      ResourceLoader resourceLoader) {
    this.labProperties = labProperties;
    this.store = store;
    this.objectMapper = objectMapper;
    this.upgradeEvaluator = upgradeEvaluator;
    this.serde = serde;
    this.routerScorer = routerScorer;
    this.resourceLoader = resourceLoader;
  }

  public void append(ModelReliabilityRecord record) throws Exception {
    store.append(dataDir(), record);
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
    store.append(dataDir(), scored.toRecord());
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
    store.append(dataDir(), scored.toRecord());
    return scored;
  }

  public ObjectNode evaluateAndPersistSummary() throws Exception {
    JsonNode config = loadConfig();
    UpgradeEvaluation evaluation = upgradeEvaluator.evaluate(store.readAll(dataDir()), config);
    ObjectNode summary = serde.toJson(evaluation);
    store.writeSummary(dataDir(), summary);
    log.info(
        "model_reliability window={} recommend_upgrade={}",
        evaluation.windowSize(),
        evaluation.recommendUpgrade());
    return summary;
  }

  private Path dataDir() {
    return labProperties.dataDirPath();
  }

  private JsonNode loadConfig() throws IOException {
    Resource resource = resourceLoader.getResource(CONFIG_LOCATION);
    if (!resource.exists()) {
      throw new IOException("missing " + CONFIG_LOCATION);
    }
    try (InputStream in = resource.getInputStream()) {
      return objectMapper.readTree(in);
    }
  }
}