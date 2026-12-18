package com.acme.lab.inbox.consumer.strategy;

import com.acme.lab.inbox.consumer.triage.InboxRouterTriageService;
import com.acme.lab.inbox.intake.PromptInjectionGuard;
import com.acme.lab.inbox.domain.triage.TriageOutcome;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import org.springframework.stereotype.Component;

@Component
public class RouterInboxTriageStrategy implements InboxTriageStrategy {

  private final InboxRouterTriageService routerTriage;

  public RouterInboxTriageStrategy(InboxRouterTriageService routerTriage) {
    this.routerTriage = routerTriage;
  }

  @Override
  public String mode() {
    return "router";
  }

  @Override
  public TriageOutcome triage(InboxEmailEntity email, PromptInjectionGuard.ScanResult gate)
      throws Exception {
    return routerTriage.triage(email, gate);
  }
}