package com.acme.lab.inbox.consumer.triage;

import com.acme.lab.inbox.domain.triage.TriageDocument;
import com.acme.lab.inbox.domain.triage.TriageDocumentSerde;
import com.acme.lab.inbox.domain.triage.TriageMemento;
import com.acme.lab.inbox.domain.triage.TriageMementoReason;
import com.acme.lab.inbox.persistence.EmailTriageRunRepository;
import com.acme.lab.inbox.persistence.entity.EmailTriageRunEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Caretaker (GoF): restaura snapshot anterior no novo brief em retry/redelivery. */
@Component
public class TriageMementoCaretaker {

  private static final Logger log = LoggerFactory.getLogger(TriageMementoCaretaker.class);

  private final EmailTriageRunRepository triageRuns;
  private final ObjectMapper objectMapper;

  public TriageMementoCaretaker(EmailTriageRunRepository triageRuns, ObjectMapper objectMapper) {
    this.triageRuns = triageRuns;
    this.objectMapper = objectMapper;
  }

  public TriageDocument attachPriorIfReprocess(
      UUID emailId, TriageDocument next, int kafkaAttempt, int retryCount) {
    TriageMementoReason reason = TriageMementoReason.fromAttempts(kafkaAttempt, retryCount);
    if (reason == null) {
      return next;
    }
    return triageRuns
        .findFirstByEmailIdOrderByCreatedAtDesc(emailId)
        .map(run -> attach(emailId, next, run, reason))
        .orElse(next);
  }

  private TriageDocument attach(
      UUID emailId,
      TriageDocument next,
      EmailTriageRunEntity priorRun,
      TriageMementoReason reason) {
    TriageDocument prior =
        TriageDocumentSerde.fromMap(priorRun.getBrief(), objectMapper);
    TriageMemento memento = TriageMemento.capture(prior, reason, priorRun.getId());
    log.info(
        "triage_memento_attached emailId={} reason={} priorRunId={}",
        emailId,
        reason.wireName(),
        priorRun.getId());
    return next.withPriorTriage(memento);
  }
}