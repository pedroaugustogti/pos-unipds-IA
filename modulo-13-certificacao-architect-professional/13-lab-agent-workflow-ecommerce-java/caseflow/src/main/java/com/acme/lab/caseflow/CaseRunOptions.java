package com.acme.lab.caseflow;

public record CaseRunOptions(boolean orchestrated) {

  public static CaseRunOptions defaults() {
    return new CaseRunOptions(false);
  }

  public static CaseRunOptions withOrchestration() {
    return new CaseRunOptions(true);
  }
}