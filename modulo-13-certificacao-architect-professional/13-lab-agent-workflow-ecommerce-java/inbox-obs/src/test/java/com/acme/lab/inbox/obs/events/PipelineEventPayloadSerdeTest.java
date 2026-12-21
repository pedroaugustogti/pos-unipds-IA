package com.acme.lab.inbox.obs.events;

import static org.junit.jupiter.api.Assertions.assertEquals;

import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

class PipelineEventPayloadSerdeTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  @Test
  void serdeKafkaConsume() {
    var map =
        PipelineEventPayloadSerde.toMap(new PipelineEventPayload.KafkaConsume(3), jsonMapper);
    assertEquals(3, map.get("attempt"));
  }

  @Test
  void emptyPayloadIsEmptyMap() {
    assertEquals(0, PipelineEventPayloadSerde.toMap(PipelineEventPayload.Empty.INSTANCE, jsonMapper).size());
  }

  @Test
  void modelRouteDoneWireFields() {
    var done =
        new PipelineEventPayload.ModelRouteDone(
            "refund",
            java.util.List.of("lookup_order"),
            2,
            100,
            50,
            10,
            5,
            true,
            true,
            "haiku",
            1200L);
  var map = PipelineEventPayloadSerde.toMap(done, jsonMapper);
    assertEquals("refund", map.get("intent"));
    assertEquals(2, map.get("turns"));
  }

  @Test
  void phaseWireNamesMatchE2eConfig() {
    assertEquals("kafka_publish", InboxPipelinePhase.KAFKA_PUBLISH.wireName());
    assertEquals("model_route_start", InboxPipelinePhase.MODEL_ROUTE_START.wireName());
    assertEquals("db_load_history", InboxPipelinePhase.DB_LOAD_HISTORY.wireName());
  }
}