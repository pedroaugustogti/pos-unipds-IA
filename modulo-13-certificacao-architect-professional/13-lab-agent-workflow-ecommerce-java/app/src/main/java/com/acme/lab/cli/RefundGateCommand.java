package com.acme.lab.cli;

import com.acme.lab.hitl.RefundApprovalStore;
import com.acme.lab.hitl.RefundGateResult;
import com.acme.lab.hitl.RefundPolicyService;
import com.acme.lab.hitl.RefundRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Paridade {@code mcp/scripts/refund-gate.mjs}. */
@Component
@Order(10)
public class RefundGateCommand implements LabCommand {

  private final RefundPolicyService policyService;
  private final RefundApprovalStore approvalStore;
  private final ObjectMapper objectMapper;

  public RefundGateCommand(
      RefundPolicyService policyService,
      RefundApprovalStore approvalStore,
      ObjectMapper objectMapper) {
    this.policyService = policyService;
    this.approvalStore = approvalStore;
    this.objectMapper = objectMapper;
  }

  @Override
  public String name() {
    return "refund-gate";
  }

  @Override
  public boolean supports(CliArguments arguments) {
    return arguments.hasFlag("--refund-gate-eval") || arguments.hasFlag("--refund-gate-approve");
  }

  @Override
  public int execute(CliArguments arguments) throws Exception {
    if (arguments.hasFlag("--refund-gate-eval")) {
      return evaluate(arguments);
    }
    return approve(arguments);
  }

  private int evaluate(CliArguments arguments) throws Exception {
    RefundRequest request = parseEvalRequest(arguments);
    RefundGateResult result = policyService.evaluate(request);
    System.out.println(objectMapper.writeValueAsString(result));
    return result.canExecute() ? 0 : 2;
  }

  private RefundRequest parseEvalRequest(CliArguments arguments) throws Exception {
    String json = arguments.flagValue("--refund-gate-eval").orElse(null);
    if (json != null && json.startsWith("{")) {
      return objectMapper.readValue(json, RefundRequest.class);
    }
    return new RefundRequest(
        arguments.requireFlag("--order"),
        Long.parseLong(arguments.requireFlag("--amount")),
        arguments.requireFlag("--reason"),
        arguments.flagValue("--currency").orElse(null));
  }

  private int approve(CliArguments arguments) throws Exception {
    String order = arguments.requireFlag("--order");
    long amount = Long.parseLong(arguments.requireFlag("--amount"));
    String reason = arguments.requireFlag("--reason");
    String approver = arguments.requireFlag("--approver");
    int ttlHours = arguments.intOption("--ttl-hours", 24);
    String currency = arguments.flagValue("--currency").orElse(null);

    System.out.print(
        "Aprovar refund "
            + order
            + " / "
            + amount
            + " cents / "
            + reason
            + " (expira em "
            + ttlHours
            + "h)? [digite APROVAR]: ");
    String answer;
    try (Scanner scanner =
        new Scanner(new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)))) {
      answer = scanner.hasNextLine() ? scanner.nextLine().trim() : "";
    }
    if (!"APROVAR".equals(answer)) {
      System.err.println("aprovação cancelada");
      return 1;
    }
    var path = approvalStore.writeApproval(order, amount, reason, currency, approver, ttlHours);
    System.out.println("aprovação gravada: " + path);
    return 0;
  }
}