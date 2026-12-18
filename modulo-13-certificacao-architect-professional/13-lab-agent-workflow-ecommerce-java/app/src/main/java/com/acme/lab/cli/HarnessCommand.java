package com.acme.lab.cli;

import com.acme.lab.eval.AccuracyHarnessService;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(20)
public class HarnessCommand implements LabCommand {

  private final AccuracyHarnessService harnessService;

  public HarnessCommand(AccuracyHarnessService harnessService) {
    this.harnessService = harnessService;
  }

  @Override
  public String name() {
    return "harness";
  }

  @Override
  public boolean supports(CliArguments arguments) {
    return arguments.hasFlag("--harness");
  }

  @Override
  public int execute(CliArguments arguments) throws Exception {
    return harnessService.run(arguments);
  }
}