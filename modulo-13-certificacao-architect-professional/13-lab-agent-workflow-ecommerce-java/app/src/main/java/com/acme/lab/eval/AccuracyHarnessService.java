package com.acme.lab.eval;

import com.acme.lab.caseflow.CaseReportPublisher;
import com.acme.lab.caseflow.CaseRunReport;
import com.acme.lab.caseflow.CaseRunner;
import com.acme.lab.cli.CliArguments;
import com.acme.lab.config.LabProperties;
import com.acme.lab.eval.reliability.HarnessReliabilityRecorder;
import com.acme.lab.eval.reliability.ModelReliabilityService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AccuracyHarnessService {

  private static final Logger log = LoggerFactory.getLogger(AccuracyHarnessService.class);

  private final LabProperties labProperties;
  private final CaseRunner caseRunner;
  private final ObjectMapper objectMapper;
  private final ModelReliabilityService reliabilityService;
  private final HarnessReliabilityRecorder harnessReliabilityRecorder;
  private final CaseReportPublisher reportPublisher;

  public AccuracyHarnessService(
      LabProperties labProperties,
      CaseRunner caseRunner,
      ObjectMapper objectMapper,
      ModelReliabilityService reliabilityService,
      HarnessReliabilityRecorder harnessReliabilityRecorder,
      CaseReportPublisher reportPublisher) {
    this.labProperties = labProperties;
    this.caseRunner = caseRunner;
    this.objectMapper = objectMapper;
    this.reliabilityService = reliabilityService;
    this.harnessReliabilityRecorder = harnessReliabilityRecorder;
    this.reportPublisher = reportPublisher;
  }

  public int run(CliArguments cli) throws Exception {
    if (!CliArguments.harnessDryRunEnabled(cli.raw())) {
      log.error("harness exige HARNESS_DRY_RUN=1 ou flag --live");
      return 2;
    }

    int runsPerCase = cli.intOption("--runs", 5);
    String onlyOrderId = cli.flagValue("--only").orElse(null);

    Path configPath = Path.of(labProperties.nodeLabRoot(), "config", "test", "acerto-cases.json");
    JsonNode harnessConfig = objectMapper.readTree(configPath.toFile());
    if (harnessConfig.has("runs_per_case")) {
      runsPerCase = harnessConfig.path("runs_per_case").asInt(runsPerCase);
    }

    Path inboxDir = Path.of(labProperties.nodeLabRoot(), "data", "harness", "inbox");
    HarnessResultAccumulator accumulator = new HarnessResultAccumulator(objectMapper);

    for (JsonNode caseDefinition : harnessConfig.path("cases")) {
      String orderId = caseDefinition.path("order_id").asText();
      if (onlyOrderId != null && !onlyOrderId.equals(orderId)) {
        continue;
      }
      executeCaseSeries(caseDefinition, orderId, runsPerCase, inboxDir, accumulator);
    }

    ObjectNode summary = accumulator.toSummaryJson();
    summary.set("model_reliability", reliabilityService.evaluateAndPersistSummary());

    Path outputDir = Path.of(labProperties.nodeLabRoot(), "data", "harness");
    Files.createDirectories(outputDir);
    Path outputFile = outputDir.resolve("acerto-java-" + System.currentTimeMillis() + ".json");
    objectMapper.writerWithDefaultPrettyPrinter().writeValue(outputFile.toFile(), summary);

    int total = summary.path("total").asInt();
    int passed = summary.path("passed").asInt();
    log.info("harness end file={} passed={}/{}", outputFile, passed, total);
    return passed == total && total > 0 ? 0 : 1;
  }

  private void executeCaseSeries(
      JsonNode caseDefinition,
      String orderId,
      int runsPerCase,
      Path inboxDir,
      HarnessResultAccumulator accumulator)
      throws Exception {
    for (int run = 1; run <= runsPerCase; run++) {
      String emlName = orderId + "-r" + run + ".eml";
      Path emlPath = inboxDir.resolve(emlName);
      if (!Files.isRegularFile(emlPath)) {
        log.warn("harness eml ausente path={}", emlPath);
        continue;
      }
      log.info("harness run orderId={} run={}/{}", orderId, run, runsPerCase);
      CaseRunReport report = caseRunner.run(emlPath);
      Path reportPath = reportPublisher.publish(report, emlName, true);
      JsonNode reportJson = objectMapper.readTree(reportPath.toFile());
      AccuracyScorer.ScoreResult score = AccuracyScorer.score(caseDefinition, reportJson);
      reliabilityService.append(
          harnessReliabilityRecorder.recordHarnessRun(
              caseDefinition,
              score,
              resolveModel(reportJson),
              orderId,
              run,
              report.toolInvocations()));
      accumulator.addRun(orderId, run, score, reportPath, reportJson);
    }
  }

  private String resolveModel(JsonNode caseReport) {
    JsonNode turns = caseReport.path("metrics").path("turn_usage");
    if (turns.isArray() && !turns.isEmpty()) {
      String fromTurn = turns.get(0).path("model").asText(null);
      if (fromTurn != null && !fromTurn.isBlank()) {
        return fromTurn;
      }
    }
    return labProperties.leadModel();
  }
}