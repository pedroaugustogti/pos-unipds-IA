package com.acme.lab.inbox.producer;

import com.acme.lab.inbox.config.InboxProperties;
import com.acme.lab.inbox.producer.cloudflare.InboxPollConfig;
import com.acme.lab.inbox.producer.cloudflare.InboxPollConfigLoader;
import java.io.IOException;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.IntervalTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "acme.inbox", name = "poll-enabled", havingValue = "true")
public class InboxKvPollSchedulingConfiguration implements SchedulingConfigurer {

  private static final Logger log = LoggerFactory.getLogger(InboxKvPollSchedulingConfiguration.class);

  private final SyncAndEnqueueService syncService;
  private final InboxProperties properties;
  private final InboxPollConfigLoader pollConfigLoader;

  public InboxKvPollSchedulingConfiguration(
      SyncAndEnqueueService syncService,
      InboxProperties properties,
      InboxPollConfigLoader pollConfigLoader) {
    this.syncService = syncService;
    this.properties = properties;
    this.pollConfigLoader = pollConfigLoader;
  }

  @Override
  public void configureTasks(ScheduledTaskRegistrar registrar) {
    Duration interval = resolveInterval();
    log.info("poll_scheduler enabled fixedDelay={}", interval);
    // Evita corrida com startup_sync (KV lento): 1º tick após catch-up inicial
    registrar.addFixedDelayTask(new IntervalTask(this::pollTick, interval, interval));
  }

  private void pollTick() {
    try {
      SyncAndEnqueueService.SyncStats stats = syncService.syncOnce();
      log.info(
          "poll_tick inserted={} enqueued={} skipped={}",
          stats.inserted(),
          stats.enqueued(),
          stats.skipped());
    } catch (Exception e) {
      log.error("poll_tick_failed", e);
    }
  }

  private Duration resolveInterval() {
    int seconds = properties.pollIntervalSeconds();
    if (seconds <= 0 && properties.cloudflareKvMailbox()) {
      try {
        InboxPollConfig cfg = pollConfigLoader.load();
        if (cfg.poll() != null && cfg.poll().intervalSeconds() != null) {
          seconds = cfg.poll().intervalSeconds();
        }
      } catch (IOException e) {
        log.warn("poll_interval_fallback config_load_failed={}", e.getMessage());
      }
    }
    if (seconds <= 0) {
      seconds = Math.max(1, properties.pollDefaultIntervalSeconds());
    }
    return Duration.ofSeconds(seconds);
  }
}