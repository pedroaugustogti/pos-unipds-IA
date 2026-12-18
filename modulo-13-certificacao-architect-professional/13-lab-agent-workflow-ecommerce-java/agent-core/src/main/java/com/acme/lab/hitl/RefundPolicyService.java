package com.acme.lab.hitl;

import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import org.springframework.stereotype.Service;

/** Paridade {@code evaluateRefundDecision} + {@code loadRefundPolicy}. */
@Service
public class RefundPolicyService {

  private final LabProperties labProperties;
  private final ObjectMapper objectMapper;
  private final RefundApprovalStore approvalStore;

  public RefundPolicyService(
      LabProperties labProperties,
      ObjectMapper objectMapper,
      RefundApprovalStore approvalStore) {
    this.labProperties = labProperties;
    this.objectMapper = objectMapper;
    this.approvalStore = approvalStore;
  }

  public RefundPolicy loadPolicy() throws IOException {
    Path json = Path.of(labProperties.nodeLabRoot(), "policy", "hitl-refund.json");
    if (!Files.isRegularFile(json)) {
      throw new IOException("policy missing: " + json);
    }
    return objectMapper.readValue(json.toFile(), RefundPolicy.class);
  }

  public RefundGateResult evaluate(RefundRequest args) {
    return evaluate(args, 0);
  }

  public RefundGateResult evaluate(RefundRequest args, long refundedBeforeCents) {
    try {
      RefundPolicy policy = loadPolicy();
      RefundApproval approval = approvalStore.read(args.orderId()).orElse(null);
      return evaluateDecision(policy, args, refundedBeforeCents, approval, Instant.now());
    } catch (Exception e) {
      return new RefundGateResult(
          "hitl", false, args.amountCents(), "gate indisponível: " + e.getMessage(), "gate_unavailable");
    }
  }

  static RefundGateResult evaluateDecision(
      RefundPolicy policy,
      RefundRequest args,
      long refundedBeforeCents,
      RefundApproval approval,
      Instant now) {
    long exposure = refundedBeforeCents + args.amountCents();
    if (policy.requireHumanApprovalAll()) {
      var check = checkApproval(approval, args, now);
      return new RefundGateResult(
          "hitl",
          check.ok(),
          exposure,
          "require_human_approval_all: " + check.reason(),
          check.code());
    }
    long auto = policy.autoMaxCents();
    if (exposure <= auto) {
      return new RefundGateResult(
          "auto",
          true,
          exposure,
          "exposure " + exposure + " <= auto_max_cents " + auto,
          "auto_within_limit");
    }
    var check = checkApproval(approval, args, now);
    return new RefundGateResult(
        "hitl",
        check.ok(),
        exposure,
        "exposure " + exposure + " > auto_max_cents " + auto + ": " + check.reason(),
        check.code());
  }

  private static ApprovalCheck checkApproval(RefundApproval approval, RefundRequest args, Instant now) {
    if (approval == null) {
      return new ApprovalCheck(false, "approval_missing", "missing approval file");
    }
    if (Boolean.TRUE.equals(approval.invalid())) {
      return new ApprovalCheck(false, "approval_invalid", "approval file is not valid JSON");
    }
    if (!Boolean.TRUE.equals(approval.approved())) {
      return new ApprovalCheck(false, "approval_not_approved", "approval.approved is not true");
    }
    if (approval.consumedAt() != null && !approval.consumedAt().isBlank()) {
      return new ApprovalCheck(false, "approval_consumed", "approval already consumed");
    }
    if (!approval.validFor(now)) {
      return new ApprovalCheck(false, "approval_expired", "approval expired or without expires_at");
    }
    if (!RefundArgsHasher.hash(args).equals(approval.argsHash())) {
      return new ApprovalCheck(false, "approval_mismatch", "approval args_hash mismatch (bind_approval_to)");
    }
    return new ApprovalCheck(true, "approval_valid", "approval bound to args");
  }

  private record ApprovalCheck(boolean ok, String code, String reason) {}
}