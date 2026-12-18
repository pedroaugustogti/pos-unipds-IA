package com.acme.lab.caseflow;

import java.io.IOException;
import org.springframework.stereotype.Service;

@Service
public class CaseRunnerLeadTriageAdapter implements LeadTriagePort {

  private final CaseRunner caseRunner;

  public CaseRunnerLeadTriageAdapter(CaseRunner caseRunner) {
    this.caseRunner = caseRunner;
  }

  @Override
  public CaseRunReport runMimeContent(String mimeContent, String labelForLog) throws IOException {
    return caseRunner.runMimeContent(mimeContent, labelForLog);
  }
}