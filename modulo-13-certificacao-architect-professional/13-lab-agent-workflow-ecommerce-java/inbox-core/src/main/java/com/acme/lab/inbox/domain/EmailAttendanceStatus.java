package com.acme.lab.inbox.domain;

/** Espelha o tipo Postgres {@code email_attendance_status} ({@code infra/db/init/002, 011}). */
public enum EmailAttendanceStatus {
  PENDING,
  IN_PROCESS,
  /** Respondido ao cliente, mas depende de ação humana (aprovação HITL / refund pelo lead). */
  AWAITING_APPROVAL,
  RESOLVED,
  CANCELLED
}
