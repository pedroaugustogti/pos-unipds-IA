package com.acme.lab.inbox.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * State (GoF) via tabela de transições: centraliza regras PENDING → IN_PROCESS → terminal.
 *
 * <p>{@code AWAITING_APPROVAL} não é terminal: o caso foi respondido mas depende de ação humana, e
 * pode voltar a {@code IN_PROCESS} quando for retomado (novo consumo).
 */
public final class EmailAttendanceStateMachine {

  public enum Event {
    CONSUME_STARTED,
    TRIAGE_COMPLETED,
    RETRIES_EXHAUSTED
  }

  private EmailAttendanceStateMachine() {}

  public static EmailAttendanceStatus onConsumeStarted(EmailAttendanceStatus current) {
    return transition(
        current,
        EnumSet.of(
            EmailAttendanceStatus.PENDING,
            EmailAttendanceStatus.IN_PROCESS,
            EmailAttendanceStatus.AWAITING_APPROVAL),
        EmailAttendanceStatus.IN_PROCESS,
        Event.CONSUME_STARTED);
  }

  public static EmailAttendanceStatus statusAfterTriage(TriageAttendanceResolution resolution) {
    return switch (resolution) {
      case RESOLVED -> transitionForTriage(EmailAttendanceStatus.RESOLVED);
      case IN_PROCESS -> transitionForTriage(EmailAttendanceStatus.IN_PROCESS);
      case AWAITING_APPROVAL -> transitionForTriage(EmailAttendanceStatus.AWAITING_APPROVAL);
      case CANCELLED -> transitionForTriage(EmailAttendanceStatus.CANCELLED);
    };
  }

  public static EmailAttendanceStatus onRetriesExhausted(EmailAttendanceStatus current) {
    return transition(
        current,
        EnumSet.of(EmailAttendanceStatus.IN_PROCESS),
        EmailAttendanceStatus.CANCELLED,
        Event.RETRIES_EXHAUSTED);
  }

  public static boolean isTerminal(EmailAttendanceStatus status) {
    return status == EmailAttendanceStatus.RESOLVED || status == EmailAttendanceStatus.CANCELLED;
  }

  private static EmailAttendanceStatus transitionForTriage(EmailAttendanceStatus target) {
    // Triage sempre parte de IN_PROCESS no consumer; validação na aplicação do update.
    return target;
  }

  public static void ensureTriageUpdate(EmailAttendanceStatus current, EmailAttendanceStatus target) {
    if (current != EmailAttendanceStatus.IN_PROCESS) {
      throw new IllegalStateException(
          "triage_update from=" + current + " to=" + target + " allowed only from IN_PROCESS");
    }
    if (target != EmailAttendanceStatus.RESOLVED
        && target != EmailAttendanceStatus.CANCELLED
        && target != EmailAttendanceStatus.IN_PROCESS
        && target != EmailAttendanceStatus.AWAITING_APPROVAL) {
      throw new IllegalStateException("triage_update invalid target=" + target);
    }
  }

  private static EmailAttendanceStatus transition(
      EmailAttendanceStatus current,
      Set<EmailAttendanceStatus> allowedFrom,
      EmailAttendanceStatus target,
      Event event) {
    if (current == null) {
      current = EmailAttendanceStatus.PENDING;
    }
    if (!allowedFrom.contains(current)) {
      throw new IllegalStateException(
          "transition " + event + " rejected: from=" + current + " to=" + target);
    }
    return target;
  }
}