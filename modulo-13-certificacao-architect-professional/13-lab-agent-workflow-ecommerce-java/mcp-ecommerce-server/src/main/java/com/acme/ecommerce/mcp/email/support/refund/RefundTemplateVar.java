package com.acme.ecommerce.mcp.email.support.refund;

/** Chaves de {@code template_vars} só do template support-refund. */
public final class RefundTemplateVar {

  public static final String REFUND_STATUS = "refund_status";
  public static final String REFUND_AMOUNT = "refund_amount";
  public static final String REFUND_REASON = "refund_reason";
  /** HTML (sem escape no template); vazio quando o estado do pedido não pede aviso. */
  public static final String REFUND_NOTICE_HTML = "refund_notice_html";
  /** HTML (sem escape no template) da lista de próximos passos. */
  public static final String REFUND_NEXT_STEPS_HTML = "refund_next_steps_html";

  private RefundTemplateVar() {}
}
