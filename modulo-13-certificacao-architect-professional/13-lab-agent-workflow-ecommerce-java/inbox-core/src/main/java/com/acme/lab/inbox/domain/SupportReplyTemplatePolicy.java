package com.acme.lab.inbox.domain;

import java.util.Optional;

/**
 * Template de resposta exigido pelo intent do caso. O modelo escolhe o template, mas um caso de
 * refund nunca pode sair com outro template (ex.: support-delivery).
 */
public final class SupportReplyTemplatePolicy {

  public static final String SUPPORT_REFUND = "support-refund";

  private SupportReplyTemplatePolicy() {}

  /** Vazio quando o intent não exige um template específico. */
  public static Optional<String> requiredTemplate(String intent) {
    return TriageResolutionPolicy.isRefund(intent) ? Optional.of(SUPPORT_REFUND) : Optional.empty();
  }
}
