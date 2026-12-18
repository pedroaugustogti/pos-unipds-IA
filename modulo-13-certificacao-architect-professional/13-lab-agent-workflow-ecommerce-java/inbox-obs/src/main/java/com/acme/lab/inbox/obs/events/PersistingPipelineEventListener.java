package com.acme.lab.inbox.obs.events;

import com.acme.lab.inbox.obs.ObsProperties;
import com.acme.lab.inbox.obs.ProcessEventWriter;
import com.acme.lab.inbox.obs.ProcessEventWriter.ProcessEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(100)
public class PersistingPipelineEventListener implements InboxPipelineEventListener {

  private static final Logger log = LoggerFactory.getLogger(PersistingPipelineEventListener.class);

  private final ObsProperties properties;
  private final Optional<ProcessEventWriter> writer;
  private final ObjectMapper objectMapper;

  public PersistingPipelineEventListener(
      ObsProperties properties, Optional<ProcessEventWriter> writer, ObjectMapper objectMapper) {
    this.properties = properties;
    this.writer = writer;
    this.objectMapper = objectMapper;
  }

  @Override
  public void onEvent(InboxPipelineEvent event) {
    if (!properties.enabled() || writer.isEmpty()) {
      return;
    }
    try {
      Map<String, Object> payload =
          PipelineEventPayloadSerde.toMap(event.payload(), objectMapper);
      writer
          .get()
          .append(
              new ProcessEvent(
                  event.emailId(),
                  null,
                  properties.service(),
                  event.phase().wireName(),
                  event.level(),
                  event.durationMs(),
                  event.correlationId(),
                  payload));
    } catch (Exception e) {
      log.warn(
          "process_events_persist_error phase={} emailId={}",
          event.phase().wireName(),
          event.emailId(),
          e);
    }
  }
}