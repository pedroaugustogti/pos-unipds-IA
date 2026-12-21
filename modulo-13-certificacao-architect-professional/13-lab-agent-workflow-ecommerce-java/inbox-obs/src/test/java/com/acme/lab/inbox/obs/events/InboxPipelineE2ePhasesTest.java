package com.acme.lab.inbox.obs.events;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Fases em {@code classpath:/pipeline/e2e-expected-phases.json} cobertas no enum Java. */
class InboxPipelineE2ePhasesTest {

  @Test
  void javaEnumDefinesE2eWireNames() throws Exception {
    JsonMapper mapper = JsonMapper.builder().build();
    try (InputStream in = new ClassPathResource("pipeline/e2e-expected-phases.json").getInputStream()) {
      JsonNode root = mapper.readTree(in);
      Set<String> javaPhases =
          Stream.of(InboxPipelinePhase.values())
              .map(InboxPipelinePhase::wireName)
              .collect(Collectors.toSet());
      for (JsonNode phase : root.path("expectedPhases")) {
        String wire = phase.asText();
        assertTrue(javaPhases.contains(wire), "missing phase wireName: " + wire);
      }
    }
  }
}