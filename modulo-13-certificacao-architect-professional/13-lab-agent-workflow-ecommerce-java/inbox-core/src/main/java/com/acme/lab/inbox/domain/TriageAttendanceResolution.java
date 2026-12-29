package com.acme.lab.inbox.domain;

/** Resultado de atendimento após triage (antes de persistir em {@link EmailAttendanceStatus}). */
public enum TriageAttendanceResolution {
  RESOLVED,
  IN_PROCESS,
  /** Cliente respondido; falta ação humana (ver {@link TriageResolutionPolicy}). */
  AWAITING_APPROVAL,
  CANCELLED;

  public EmailAttendanceStatus toAttendanceStatus() {
    return EmailAttendanceStateMachine.statusAfterTriage(this);
  }
}
