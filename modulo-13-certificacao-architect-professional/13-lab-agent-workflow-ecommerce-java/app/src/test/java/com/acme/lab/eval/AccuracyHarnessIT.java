package com.acme.lab.eval;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.acme.lab.cli.CliArguments;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@Tag("live-llm")
@EnabledIfEnvironmentVariable(named = "ANTHROPIC_API_KEY", matches = ".+")
@EnabledIfEnvironmentVariable(named = "HARNESS_DRY_RUN", matches = "1|true|TRUE")
@SpringBootTest
@TestPropertySource(properties = "acme.lab.case-cli-enabled=false")
class AccuracyHarnessIT {

  @Autowired AccuracyHarnessService harnessService;

  @Test
  void harnessSingleCasePasses() throws Exception {
    CliArguments cli = new CliArguments(new String[] {"--harness", "--runs", "1", "--only", "10001"});
    assertEquals(0, harnessService.run(cli));
  }
}