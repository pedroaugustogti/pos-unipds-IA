package com.acme.lab.caseflow.report;

import com.acme.lab.caseflow.CaseRunReport;
import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.stereotype.Component;

/** Adapter: domínio tipado → arquivo JSON (única responsabilidade de I/O). */
@Component
public class CaseReportSerializer {

  private final LabProperties labProperties;
  private final ObjectMapper objectMapper;
  private final CaseReportAssembler assembler;

  public CaseReportSerializer(
      LabProperties labProperties,
      ObjectMapper objectMapper,
      CaseReportAssembler assembler) {
    this.labProperties = labProperties;
    this.objectMapper = objectMapper;
    this.assembler = assembler;
  }

  public Path write(String caseId, CaseRunReport report, boolean dryRun) throws IOException {
    CaseReportDocument document = assembler.assemble(caseId, report, dryRun);
    Path dir = Path.of(labProperties.casesOutputDir());
    Files.createDirectories(dir);
    Path out = dir.resolve(caseId + ".json");
    objectMapper.writerWithDefaultPrettyPrinter().writeValue(out.toFile(), document);
    return out;
  }
}