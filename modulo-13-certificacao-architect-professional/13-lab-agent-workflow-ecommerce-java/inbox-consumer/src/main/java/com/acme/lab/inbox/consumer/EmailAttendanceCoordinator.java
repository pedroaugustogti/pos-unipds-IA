package com.acme.lab.inbox.consumer;

import com.acme.lab.inbox.domain.EmailAttendanceStateMachine;
import com.acme.lab.inbox.domain.EmailAttendanceStatus;
import com.acme.lab.inbox.domain.TriageAttendanceResolution;
import com.acme.lab.inbox.persistence.InboxEmailRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Facade: aplica transições validadas no repositório. */
@Component
public class EmailAttendanceCoordinator {

  private final InboxEmailRepository emails;

  public EmailAttendanceCoordinator(InboxEmailRepository emails) {
    this.emails = emails;
  }

  public void markConsumeStarted(UUID emailId, EmailAttendanceStatus current) {
    EmailAttendanceStatus next = EmailAttendanceStateMachine.onConsumeStarted(current);
    emails.markConsumed(emailId, next);
  }

  public void applyTriageResult(UUID emailId, EmailAttendanceStatus current, TriageAttendanceResolution resolution) {
    EmailAttendanceStatus target = resolution.toAttendanceStatus();
    EmailAttendanceStateMachine.ensureTriageUpdate(current, target);
    emails.updateStatus(emailId, target);
  }

  public void markRetriesExhausted(UUID emailId, EmailAttendanceStatus current) {
    EmailAttendanceStatus next = EmailAttendanceStateMachine.onRetriesExhausted(current);
    emails.updateStatus(emailId, next);
  }
}