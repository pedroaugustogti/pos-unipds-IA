package com.acme.lab.inbox.obs.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(0)
public class LoggingPipelineEventListener implements InboxPipelineEventListener {

  private static final Logger log = LoggerFactory.getLogger(LoggingPipelineEventListener.class);

  @Override
  public void onEvent(InboxPipelineEvent event) {
    log.info(
        "phase={} correlationId={} level={} durationMs={} payloadType={}",
        event.phase().wireName(),
        event.correlationId(),
        event.level(),
        event.durationMs(),
        event.payload().getClass().getSimpleName());
  }
}