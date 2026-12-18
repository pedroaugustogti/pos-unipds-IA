package com.acme.lab.inbox.consumer.strategy;

import com.acme.lab.inbox.intake.PromptInjectionGuard;
import com.acme.lab.inbox.domain.triage.TriageOutcome;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;

/** Strategy (GoF): modo router | lead | stub. */
public interface InboxTriageStrategy {

  String mode();

  TriageOutcome triage(InboxEmailEntity email, PromptInjectionGuard.ScanResult gate) throws Exception;
}