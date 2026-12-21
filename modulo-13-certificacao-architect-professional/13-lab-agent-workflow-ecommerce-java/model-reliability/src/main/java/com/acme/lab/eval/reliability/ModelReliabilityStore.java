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

  public void append(Path dataDir, ModelReliabilityRecord record) throws IOException {
    ensureLayout(dataDir);
    ObjectNode json = serde.toJson(record);
    appendLine(dataFile(dataDir), objectMapper.writeValueAsString(json));
    appendLine(scorecardFile(dataDir), ReliabilityScorecardCsv.formatRow(json));
  }

  public void writeSummary(Path dataDir, JsonNode summary) throws IOException {
    ensureLayout(dataDir);
    objectMapper.writerWithDefaultPrettyPrinter().writeValue(summaryFile(dataDir).toFile(), summary);
  }

  public List<ModelReliabilityRecord> readAll(Path dataDir) throws IOException {
    Path jsonl = dataFile(dataDir);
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

  private static void ensureLayout(Path dataDir) throws IOException {
    Files.createDirectories(dataDir.resolve("model-reliability"));
    Path csv = scorecardFile(dataDir);
    if (!Files.isRegularFile(csv)) {
      Files.writeString(csv, ReliabilityScorecardCsv.HEADER, StandardCharsets.UTF_8);
    }
  }

  private static Path dataFile(Path dataDir) {
    return dataDir.resolve("model-reliability/scores.jsonl");
  }

  private static Path scorecardFile(Path dataDir) {
    return dataDir.resolve("model-reliability/scorecard.csv");
  }

  private static Path summaryFile(Path dataDir) {
    return dataDir.resolve("model-reliability/latest-summary.json");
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