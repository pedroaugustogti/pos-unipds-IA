package com.acme.lab.cli;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(0)
@ConditionalOnProperty(prefix = "acme.lab", name = "case-cli-enabled", havingValue = "true")
public class LabCommandDispatcher implements CommandLineRunner {

  private static final Logger log = LoggerFactory.getLogger(LabCommandDispatcher.class);

  private final List<LabCommand> commands;

  public LabCommandDispatcher(List<LabCommand> commands) {
    this.commands = commands;
  }

  @Override
  public void run(String... args) throws Exception {
    CliArguments cli = new CliArguments(args);
    for (LabCommand command : commands) {
      if (command.supports(cli)) {
        log.info("lab_cli command={} args={}", command.name(), cli);
        int exitCode = command.execute(cli);
        System.exit(exitCode);
      }
    }
    if (!cli.isEmpty()) {
      log.warn("lab_cli nenhum comando reconheceu os argumentos: {}", cli);
    }
    log.info(
        "lab_cli idle — modos: --case=<.eml> [--orchestrated] | --harness | --model-reliability |"
            + " --refund-gate-eval | --refund-gate-approve | --inbox-timeline=<emailId>");
  }
}