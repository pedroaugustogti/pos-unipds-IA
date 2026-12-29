package com.acme.lab.inbox.domain;

import java.util.Locale;

/**
 * Decide o status do atendimento pelo que de fato aconteceu, não só por "a resposta foi enviada".
 *
 * <p>Regra central: pedido de refund só é {@link TriageAttendanceResolution#RESOLVED} quando o
 * refund foi executado (há {@code refund_id}). Refund respondido mas não executado espera ação
 * humana ({@link TriageAttendanceResolution#AWAITING_APPROVAL}).
 */
public final class TriageResolutionPolicy {

  /** Saídas do lead ({@code caseflow LeadOutcome}), por nome, para o core não depender do caseflow. */
  public static final String LEAD_AUTO_REFUND = "auto_refund";
  public static final String LEAD_HITL_PENDING = "hitl_pending";
  public static final String LEAD_NEEDS_INFO = "needs_info";

  private TriageResolutionPolicy() {}

  /**
   * Router (só leitura + {@code send_email}; nunca executa refund).
   *
   * @param intent intent do caso (brief ou modelo); {@code refund} nunca resolve no router
   * @param sendEmailOk {@code send_email} executado com sucesso
   */
  public static TriageAttendanceResolution forRouter(String intent, boolean sendEmailOk) {
    if (!sendEmailOk) {
      return TriageAttendanceResolution.IN_PROCESS;
    }
    return isRefund(intent)
        ? TriageAttendanceResolution.AWAITING_APPROVAL
        : TriageAttendanceResolution.RESOLVED;
  }

  /**
   * Lead (pode executar refund via gate).
   *
   * @param outcome {@code auto_refund | hitl_pending | no_refund | needs_info | denied}
   * @param replyDrafted resposta ao cliente enviada/redigida
   * @param refundId id do refund executado (vazio = não executou)
   */
  public static TriageAttendanceResolution forLead(
      String outcome, boolean replyDrafted, String refundId) {
    return forLead(outcome, replyDrafted, refundId, false);
  }

  /**
   * Lead, com a intent do e-mail. Pedido de reembolso sem refund executado nunca fecha o caso:
   * fica em {@link TriageAttendanceResolution#IN_PROCESS} (ex.: pedido sem pagamento capturado,
   * que exige ação humana ou informação), exceto quando o gate pediu aprovação.
   *
   * @param refundIntent e-mail com intent de reembolso ({@link #isRefund(String)})
   */
  public static TriageAttendanceResolution forLead(
      String outcome, boolean replyDrafted, String refundId, boolean refundIntent) {
    String o = outcome == null ? "" : outcome.trim().toLowerCase(Locale.ROOT);
    if (LEAD_HITL_PENDING.equals(o)) {
      return TriageAttendanceResolution.AWAITING_APPROVAL;
    }
    boolean refundExecuted = refundId != null && !refundId.isBlank();
    if (refundIntent && !refundExecuted) {
      return TriageAttendanceResolution.IN_PROCESS;
    }
    if (!replyDrafted || LEAD_NEEDS_INFO.equals(o) || o.isEmpty()) {
      return TriageAttendanceResolution.IN_PROCESS;
    }
    if (LEAD_AUTO_REFUND.equals(o) && (refundId == null || refundId.isBlank())) {
      // modelo disse "auto_refund" sem refund executado: incoerente, não fechar o caso
      return TriageAttendanceResolution.IN_PROCESS;
    }
    return TriageAttendanceResolution.RESOLVED;
  }

  public static boolean isRefund(String intent) {
    return intent != null && "refund".equalsIgnoreCase(intent.trim());
  }
}
