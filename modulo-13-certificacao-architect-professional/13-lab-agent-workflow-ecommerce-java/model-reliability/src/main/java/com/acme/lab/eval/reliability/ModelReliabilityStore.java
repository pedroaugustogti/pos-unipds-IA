package com.acme.lab.eval.reliability;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class ModelReliabilityStore {

  private final ObjectMapper objectMapper;
  private final ModelReliabilitySerde serde;

  public ModelReliabilityStore(ObjectMapper objectMapper, ModelReliabilitySerde serde) {
    this.objectMapper = objectMapper;
    this.serde = serde;
  }

  public void append(String nodeLabRoot, ModelReliabilityRecord record) throws IOException {
    Path root = Path.of(nodeLabRoot);
    ensureLayout(root);
    ObjectNode json = serde.toJson(record);
    appendLine(dataFile(root), objectMapper.writeValueAsString(json));
    appendLine(scorecardFile(root), ReliabilityScorecardCsv.formatRow(json));
  }

  public void writeSummary(String nodeLabRoot, JsonNode summary) throws IOException {
    Path root = Path.of(nodeLabRoot);
    ensureLayout(root);
    objectMapper.writerWithDefaultPrettyPrinter().writeValue(summaryFile(root).toFile(), summary);
  }

  public List<ModelReliabilityRecord> readAll(String nodeLabRoot) throws IOException {
    Path jsonl = dataFile(Path.of(nodeLabRoot));
    if (!Files.isRegularFile(jsonl)) {
      return List.of();
    }
    List<ModelReliabilityRecord> records = new ArrayList<>();
    for (String line : Files.readString(jsonl, StandardCharsets.UTF_8).split("\\R")) {
      if (line.isBlank()) {
        continue;
      }
      try {
        records.add(serde.fromJson((ObjectNode) objectMapper.readTree(line)));
      } catch (IOException ignored) {
        // linha corrompida: ignorar
      }
    }
    return records;
  }

  private static void ensureLayout(Path nodeLabRoot) throws IOException {
    Files.createDirectories(nodeLabRoot.resolve("data").resolve("model-reliability"));
    Path csv = scorecardFile(nodeLabRoot);
    if (!Files.isRegularFile(csv)) {
      Files.writeString(csv, ReliabilityScorecardCsv.HEADER, StandardCharsets.UTF_8);
    }
  }

  private static Path dataFile(Path nodeLabRoot) {
    return nodeLabRoot.resolve("data/model-reliability/scores.jsonl");
  }

  private static Path scorecardFile(Path nodeLabRoot) {
    return nodeLabRoot.resolve("data/model-reliability/scorecard.csv");
  }

  private static Path summaryFile(Path nodeLabRoot) {
    return nodeLabRoot.resolve("data/model-reliability/latest-summary.json");
  }

  private static void appendLine(Path target, String line) throws IOException {
    Files.writeString(
        target,
        line + "\n",
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE,
        StandardOpenOption.APPEND);
  }
}