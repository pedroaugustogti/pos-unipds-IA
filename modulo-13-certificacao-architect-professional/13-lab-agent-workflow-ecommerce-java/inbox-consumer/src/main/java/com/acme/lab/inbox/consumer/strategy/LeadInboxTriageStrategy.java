package com.acme.lab.inbox.consumer.strategy;

import com.acme.lab.inbox.consumer.triage.InboxLeadTriageService;
import com.acme.lab.inbox.intake.PromptInjectionGuard;
import com.acme.lab.inbox.domain.triage.TriageOutcome;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import org.springframework.stereotype.Component;

@Component
public class LeadInboxTriageStrategy implements InboxTriageStrategy {

  private final InboxLeadTriageService leadTriage;

  public LeadInboxTriageStrategy(InboxLeadTriageService leadTriage) {
    this.leadTriage = leadTriage;
  }

  @Override
  public String mode() {
    return "lead";
  }

  @Override
  public TriageOutcome triage(InboxEmailEntity email, PromptInjectionGuard.ScanResult gate)
      throws Exception {
    return leadTriage.triage(email, gate);
  }
}