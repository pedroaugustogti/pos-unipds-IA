package com.acme.lab.inbox.consumer.strategy;

import com.acme.lab.inbox.intake.PromptInjectionGuard;
import com.acme.lab.inbox.domain.triage.TriageDocument;
import com.acme.lab.inbox.domain.triage.TriageFocus;
import com.acme.lab.inbox.domain.TriageAttendanceResolution;
import com.acme.lab.inbox.domain.triage.TriageOutcome;
import com.acme.lab.inbox.domain.triage.TriageRoutePayload;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import org.springframework.stereotype.Component;

@Component
public class StubInboxTriageStrategy implements InboxTriageStrategy {

  @Override
  public String mode() {
    return "stub";
  }

  @Override
  public TriageOutcome triage(InboxEmailEntity email, PromptInjectionGuard.ScanResult gate) {
    String preview =
        email.getContentExtract() != null
            ? email.getContentExtract().substring(0, Math.min(200, email.getContentExtract().length()))
            : "";
    TriageDocument document =
        new TriageDocument(
            email.getId().toString(),
            "RESOLVED",
            null,
            new TriageFocus("initial", null, preview, null),
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            new TriageRoutePayload(
                null, true, "java_consumer_stub", null, null, null, null, null, null, null, null,
                null, null, null, null, null, null),
            null);
    return TriageOutcome.of(document, TriageAttendanceResolution.RESOLVED);
  }
}