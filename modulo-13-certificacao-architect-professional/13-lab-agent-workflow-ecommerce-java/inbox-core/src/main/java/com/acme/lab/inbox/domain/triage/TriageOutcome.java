package com.acme.lab.inbox.domain.triage;

import com.acme.lab.inbox.domain.TriageAttendanceResolution;

public record TriageOutcome(TriageDocument document, TriageAttendanceResolution resolution) {

  public static TriageOutcome of(TriageDocument document, TriageAttendanceResolution resolution) {
    return new TriageOutcome(document, resolution);
  }

  public boolean resolved() {
    return resolution == TriageAttendanceResolution.RESOLVED;
  }
}