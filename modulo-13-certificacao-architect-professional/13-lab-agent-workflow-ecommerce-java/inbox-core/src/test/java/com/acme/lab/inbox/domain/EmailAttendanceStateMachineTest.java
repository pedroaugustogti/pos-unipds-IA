package com.acme.lab.inbox.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class EmailAttendanceStateMachineTest {

  @Test
  void consumeStartedFromPending() {
    assertEquals(
        EmailAttendanceStatus.IN_PROCESS,
        EmailAttendanceStateMachine.onConsumeStarted(EmailAttendanceStatus.PENDING));
  }

  @Test
  void consumeStartedIdempotentInProcess() {
    assertEquals(
        EmailAttendanceStatus.IN_PROCESS,
        EmailAttendanceStateMachine.onConsumeStarted(EmailAttendanceStatus.IN_PROCESS));
  }

  @Test
  void consumeStartedRejectsTerminal() {
    assertThrows(
        IllegalStateException.class,
        () -> EmailAttendanceStateMachine.onConsumeStarted(EmailAttendanceStatus.RESOLVED));
  }

  @Test
  void triageResolutionMapsToStatus() {
    assertEquals(
        EmailAttendanceStatus.RESOLVED,
        TriageAttendanceResolution.RESOLVED.toAttendanceStatus());
    assertEquals(
        EmailAttendanceStatus.CANCELLED,
        TriageAttendanceResolution.CANCELLED.toAttendanceStatus());
  }

  @Test
  void retriesExhaustedFromInProcess() {
    assertEquals(
        EmailAttendanceStatus.CANCELLED,
        EmailAttendanceStateMachine.onRetriesExhausted(EmailAttendanceStatus.IN_PROCESS));
  }
}