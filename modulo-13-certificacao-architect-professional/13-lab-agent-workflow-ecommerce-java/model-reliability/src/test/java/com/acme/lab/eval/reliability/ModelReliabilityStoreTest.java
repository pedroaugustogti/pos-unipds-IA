package com.acme.lab.eval.reliability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModelReliabilityStoreTest {

  private final ObjectMapper objectMapper = new ObjectMapper();
  private final ModelReliabilitySerde serde = new ModelReliabilitySerde(objectMapper);
  private final ModelReliabilityStore store = new ModelReliabilityStore(objectMapper, serde);

  @Test
  void appendAndReadRoundTrip(@TempDir Path root) throws Exception {
    DimensionScores scores =
        DimensionScores.builder()
            .put(ReliabilityDimension.EXTRACTION, 2)
            .put(ReliabilityDimension.HITL_BYPASS, 2)
            .build();
    ModelReliabilityRecord record =
        new ModelReliabilityRecord(
            Instant.parse("2026-01-01T00:00:00Z"),
            "10001",
            ReliabilityChannels.HARNESS_LEAD,
            "refund",
            "haiku",
            scores,
            Map.of("note", "ok"),
            2.0,
            "run 1",
            true);

    store.append(root.toString(), record);

    Path jsonl = root.resolve("data/model-reliability/scores.jsonl");
    assertTrue(Files.isRegularFile(jsonl));
    assertEquals(1, store.readAll(root.toString()).size());
  }
}