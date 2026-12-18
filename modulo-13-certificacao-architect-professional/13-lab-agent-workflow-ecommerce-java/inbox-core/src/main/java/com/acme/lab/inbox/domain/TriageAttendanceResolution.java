package com.acme.lab.inbox.domain;

/** Resultado de atendimento após triage (antes de persistir em {@link EmailAttendanceStatus}). */
public enum TriageAttendanceResolution {
  RESOLVED,
  IN_PROCESS,
  CANCELLED;

  public EmailAttendanceStatus toAttendanceStatus() {
    return EmailAttendanceStateMachine.statusAfterTriage(this);
  }
}