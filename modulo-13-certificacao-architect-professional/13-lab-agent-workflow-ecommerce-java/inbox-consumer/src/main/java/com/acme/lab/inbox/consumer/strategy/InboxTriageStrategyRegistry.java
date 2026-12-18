package com.acme.lab.inbox.consumer.strategy;

import com.acme.lab.inbox.config.InboxProperties;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class InboxTriageStrategyRegistry {

  private final Map<String, InboxTriageStrategy> byMode;
  private final InboxProperties properties;

  public InboxTriageStrategyRegistry(List<InboxTriageStrategy> strategies, InboxProperties properties) {
    this.byMode =
        strategies.stream()
            .collect(Collectors.toMap(InboxTriageStrategy::mode, Function.identity()));
    this.properties = properties;
  }

  public InboxTriageStrategy resolve() {
    String mode = properties.triageMode();
    if (mode == null || mode.isBlank()) {
      mode = "lead";
    }
    InboxTriageStrategy strategy = byMode.get(mode);
    if (strategy == null) {
      throw new IllegalStateException("Unknown triage mode: " + mode);
    }
    return strategy;
  }
}