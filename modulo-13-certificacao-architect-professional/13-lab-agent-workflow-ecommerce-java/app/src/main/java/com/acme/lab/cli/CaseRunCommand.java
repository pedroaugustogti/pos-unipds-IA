package com.acme.lab.cli;

import com.acme.lab.caseflow.CaseRunOptions;
import com.acme.lab.caseflow.CaseRunReport;
import com.acme.lab.caseflow.CaseRunner;
import com.acme.lab.caseflow.CaseReportPublisher;
import com.acme.lab.config.LabProperties;
import com.acme.lab.observability.CaseAuditLogger;
import java.nio.file.Path;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(40)
public class CaseRunCommand implements LabCommand {

  private static final Logger log = LoggerFactory.getLogger(CaseRunCommand.class);

  private final CaseRunner caseRunner;
  private final CaseReportPublisher reportPublisher;
  private final LabProperties labProperties;
  private final CaseAuditLogger caseAuditLogger;

  public CaseRunCommand(
      CaseRunner caseRunner,
      CaseReportPublisher reportPublisher,
      LabProperties labProperties,
      CaseAuditLogger caseAuditLogger) {
    this.caseRunner = caseRunner;
    this.reportPublisher = reportPublisher;
    this.labProperties = labProperties;
    this.caseAuditLogger = caseAuditLogger;
  }

  @Override
  public String name() {
    return "case";
  }

  @Override
  public boolean supports(CliArguments arguments) {
    return arguments.casePath().isPresent();
  }

  @Override
  public int execute(CliArguments arguments) throws Exception {
    String casePath = arguments.casePath().orElseThrow();
    CaseRunOptions options =
        arguments.hasFlag("--orchestrated")
            ? CaseRunOptions.withOrchestration()
            : CaseRunOptions.defaults();

    Path eml = Path.of(casePath);
    CaseRunReport report = caseRunner.run(eml, options);
    Path reportFile =
        reportPublisher.publish(
            report, eml.getFileName().toString(), labProperties.harnessDryRun());

    caseAuditLogger.caseEnd(
        Map.of(
            "status",
            report.successful() ? "ok" : "error",
            "outcome",
            report.result() != null ? report.result().outcome().name() : null,
            "report",
            reportFile.toString()));

    if (!report.successful()) {
      log.warn("case_run falhou problems={} report={}", report.problems(), reportFile);
      return 1;
    }
    log.info("case_run ok report={}", reportFile);
    return 0;
  }
}