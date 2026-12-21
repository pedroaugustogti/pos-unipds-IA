package com.acme.lab.config;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LabSharedConfigTest {

  @Test
  void acertoCasesAndModelsExistUnderNodeLabRoot() {
    Path root = Path.of("../lab").normalize().toAbsolutePath();
    assertTrue(Files.isRegularFile(root.resolve("config/test/acerto-cases.json")), root::toString);
    assertTrue(Files.isRegularFile(root.resolve("config/models.json")));
    assertTrue(Files.isRegularFile(root.resolve("policy/hitl-refund.json")));
  }
}