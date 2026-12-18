package com.acme.lab.agent;

import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Lê {@code config/router.json} do lab 11 (maxTurns, timeout). */
@Component
public class RouterProfile {

  private static final Logger log = LoggerFactory.getLogger(RouterProfile.class);
  private static final int DEFAULT_MAX_TURNS = 8;

  private final int maxTurns;

  public RouterProfile(LabProperties labProperties, ObjectMapper objectMapper) {
    this.maxTurns = loadMaxTurns(labProperties, objectMapper);
  }

  public int maxTurns() {
    return maxTurns;
  }

  private static int loadMaxTurns(LabProperties labProperties, ObjectMapper objectMapper) {
    Path path = Path.of(labProperties.nodeLabRoot(), "config", "router.json");
    try {
      if (!Files.isRegularFile(path)) {
        log.warn("router.json ausente em {}; maxTurns={}", path, DEFAULT_MAX_TURNS);
        return DEFAULT_MAX_TURNS;
      }
      JsonNode root = objectMapper.readTree(Files.readString(path));
      int turns = root.path("maxTurns").asInt(DEFAULT_MAX_TURNS);
      return Math.max(1, turns);
    } catch (Exception e) {
      log.warn("falha ao ler {}: {}; maxTurns={}", path, e.getMessage(), DEFAULT_MAX_TURNS);
      return DEFAULT_MAX_TURNS;
    }
  }
}