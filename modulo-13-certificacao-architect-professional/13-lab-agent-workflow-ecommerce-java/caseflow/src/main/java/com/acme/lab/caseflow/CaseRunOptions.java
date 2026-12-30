package com.acme.lab.caseflow;

/**
 * Opções de execução do caso. {@code emailId} = id do e-mail na inbox (email_id do send_email);
 * null em execuções por arquivo (harness).
 */
public record CaseRunOptions(boolean orchestrated, String emailId) {

  public static CaseRunOptions defaults() {
    return new CaseRunOptions(false, null);
  }

  public static CaseRunOptions withOrchestration() {
    return new CaseRunOptions(true, null);
  }

  public CaseRunOptions withEmailId(String id) {
    return new CaseRunOptions(orchestrated, id);
  }
}
