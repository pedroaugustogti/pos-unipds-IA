package com.acme.lab.inbox.obs.events;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Fases esperadas em {@code config/test/e2e.json} (lab 11) cobertas no enum Java. */
class InboxPipelineE2ePhasesTest {

  private static final Set<String> E2E_EXPECTED =
      Set.of(
          "kafka_publish",
          "db_mark_queued",
          "kafka_consume",
          "db_mark_consumed",
          "db_load_history",
          "build_triage_brief",
          "model_route_start",
          "model_route_done",
          "triage_start",
          "triage_brief_ready");

  @Test
  void javaEnumDefinesE2eWireNames() {
    Set<String> javaPhases =
        Stream.of(InboxPipelinePhase.values())
            .map(InboxPipelinePhase::wireName)
            .collect(Collectors.toSet());
    for (String phase : E2E_EXPECTED) {
      assertTrue(javaPhases.contains(phase), "missing phase wireName: " + phase);
    }
  }
}