package com.acme.lab.inbox.consumer;

import com.acme.lab.inbox.consumer.strategy.InboxTriageStrategy;
import com.acme.lab.inbox.consumer.strategy.InboxTriageStrategyRegistry;
import com.acme.lab.inbox.consumer.triage.InboxLeadTriageService;
import com.acme.lab.inbox.intake.PromptInjectionGuard;
import com.acme.lab.inbox.consumer.triage.TriageMementoCaretaker;
import com.acme.lab.inbox.domain.triage.TriageDocument;
import com.acme.lab.inbox.domain.EmailAttendanceStatus;
import com.acme.lab.inbox.domain.triage.TriageDocumentSerde;
import com.acme.lab.inbox.domain.triage.TriageOutcome;
import com.acme.lab.inbox.obs.InboxPipelineEventService;
import com.acme.lab.inbox.obs.events.InboxPipelinePhase;
import com.acme.lab.inbox.persistence.EmailTriageRunRepository;
import com.acme.lab.inbox.persistence.InboxEmailRepository;
import com.acme.lab.inbox.persistence.entity.EmailTriageRunEntity;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsumeTriageService {

  private static final Logger log = LoggerFactory.getLogger(ConsumeTriageService.class);

  private final InboxEmailRepository emails;
  private final EmailTriageRunRepository triageRuns;
  private final InboxTriageStrategyRegistry triageStrategies;
  private final InboxPipelineEventService events;
  private final ObjectMapper objectMapper;
  private final EmailAttendanceCoordinator attendance;
  private final TriageMementoCaretaker mementoCaretaker;

  public ConsumeTriageService(
      InboxEmailRepository emails,
      EmailTriageRunRepository triageRuns,
      InboxTriageStrategyRegistry triageStrategies,
      InboxPipelineEventService events,
      ObjectMapper objectMapper,
      EmailAttendanceCoordinator attendance,
      TriageMementoCaretaker mementoCaretaker) {
    this.emails = emails;
    this.triageRuns = triageRuns;
    this.triageStrategies = triageStrategies;
    this.events = events;
    this.objectMapper = objectMapper;
    this.attendance = attendance;
    this.mementoCaretaker = mementoCaretaker;
  }

  @Transactional
  public void processEmailId(UUID emailId, int kafkaAttempt) throws Exception {
    events.kafkaConsume(emailId, kafkaAttempt);

    InboxEmailEntity email =
        emails.findById(emailId).orElseThrow(() -> new IllegalStateException("email not found"));
    attendance.markConsumeStarted(emailId, email.getStatus());
    email = emails.findById(emailId).orElseThrow();
    events.phase(emailId, InboxPipelinePhase.DB_MARK_CONSUMED);

    String scanText =
        email.getContentExtract() != null ? email.getContentExtract() : email.getContent();
    PromptInjectionGuard.ScanResult gate = PromptInjectionGuard.scan(scanText);
    events.promptInjectionGate(emailId, gate.blocked(), gate.matches().size(), gate.scannedChars());

    TriageOutcome outcome;
    if (gate.blocked()) {
      outcome = InboxLeadTriageService.blockedBrief(emailId, gate);
      events.phase(emailId, InboxPipelinePhase.TRIAGE_BLOCKED);
    } else {
      InboxTriageStrategy strategy = triageStrategies.resolve();
      long t0 = System.currentTimeMillis();
      outcome = strategy.triage(email, gate);
      if ("lead".equals(strategy.mode())) {
        events.phase(emailId, InboxPipelinePhase.LEAD_CASE_RUN);
      }
      long durationMs = System.currentTimeMillis() - t0;
      events.triageStart(emailId, outcome.resolved(), durationMs, strategy.mode());
    }

    TriageDocument toPersist =
        mementoCaretaker.attachPriorIfReprocess(
            emailId, outcome.document(), kafkaAttempt, email.getRetryCount());

    EmailTriageRunEntity run = new EmailTriageRunEntity();
    run.setEmailId(emailId);
    run.setBrief(TriageDocumentSerde.toMap(toPersist, objectMapper));
    triageRuns.save(run);

    attendance.applyTriageResult(emailId, email.getStatus(), outcome.resolution());
    EmailAttendanceStatus status = outcome.resolution().toAttendanceStatus();
    events.triageBriefReady(emailId, status.name(), outcome.resolved());
    log.info(
        "triage_saved emailId={} runId={} status={} resolved={}",
        emailId,
        run.getId(),
        status,
        outcome.resolved());
  }
}