package com.acme.lab.caseflow;

import com.acme.lab.caseflow.report.CaseReportSerializer;
import java.nio.file.Path;
import org.springframework.stereotype.Service;

/** Facade: publica relatório de caso em disco. */
@Service
public class CaseReportPublisher {

  private final CaseReportSerializer serializer;

  public CaseReportPublisher(CaseReportSerializer serializer) {
    this.serializer = serializer;
  }

  public Path publish(CaseRunReport report, String caseFileName, boolean harnessDryRun)
      throws Exception {
    return serializer.write(caseFileName, report, harnessDryRun);
  }
}