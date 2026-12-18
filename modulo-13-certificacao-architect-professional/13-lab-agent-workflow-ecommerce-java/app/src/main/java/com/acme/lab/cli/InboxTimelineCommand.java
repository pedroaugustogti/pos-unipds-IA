package com.acme.lab.cli;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Paridade {@code inbox:timeline} — hoje documenta SQL; JDBC inbox fica no consumer.
 *
 * <p>{@code SELECT phase, ts, payload FROM ecommerce_obs.process_events WHERE email_id = ? ORDER BY
 * ts ASC;}
 */
@Component
public class InboxTimelineCommand implements LabCommand {

  private static final Logger log = LoggerFactory.getLogger(InboxTimelineCommand.class);

  @Override
  public String name() {
    return "inbox-timeline";
  }

  @Override
  public boolean supports(CliArguments cli) {
    return cli.flagValue("--inbox-timeline").isPresent();
  }

  @Override
  public int execute(CliArguments cli) throws Exception {
    String emailId = cli.flagValue("--inbox-timeline").orElse(null);
    if (emailId == null || emailId.isBlank()) {
      log.error("uso: --inbox-timeline=<emailId>");
      return 2;
    }
    log.info(
        "inbox_timeline emailId={} — consulte ecommerce_obs.process_events ORDER BY ts (ver DEBUGGING.md)",
        emailId);
    System.out.println(
        "SELECT phase, ts, payload FROM ecommerce_obs.process_events WHERE email_id = '"
            + emailId
            + "' ORDER BY ts ASC;");
    return 0;
  }
}