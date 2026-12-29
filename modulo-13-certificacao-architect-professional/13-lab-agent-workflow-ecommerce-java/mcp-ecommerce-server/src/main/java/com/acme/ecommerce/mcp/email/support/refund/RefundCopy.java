package com.acme.ecommerce.mcp.email.support.refund;

import java.util.List;

/** Textos do e-mail support-refund preenchidos de forma determinística (sem LLM). */
public final class RefundCopy {

  /** Quando o agente não resume o motivo do cliente em {@code refund_reason}. */
  public static final String DEFAULT_REFUND_REASON = "Conforme descrito na sua mensagem";

  /** Campo "Valor" quando nada foi reembolsado ainda (não prometer o total do pedido). */
  public static final String AMOUNT_PENDING_REVIEW = "A definir após análise";

  static final String NOTICE_NOT_DISPATCHED_NOT_PAID =
      "Pelo nosso sistema, este pedido ainda não foi despachado e o pagamento ainda não foi"
          + " confirmado.";
  static final String NOTICE_NOT_DISPATCHED =
      "Pelo nosso sistema, este pedido ainda não foi despachado.";
  static final String NOTICE_ASK_CONFIRMATION =
      " Se você já recebeu os produtos, responda este e-mail informando a data de recebimento e,"
          + " se possível, envie fotos do problema.";

  /** Sem prazo: o projeto não define prazo de análise de reembolso. */
  static final List<String> NEXT_STEPS_UNDER_REVIEW =
      List.of(
          "Nossa equipe vai revisar a sua solicitação.",
          "Você vai receber a decisão por e-mail, neste mesmo fio.",
          "Se tiver fotos ou outros detalhes do problema, responda este e-mail com eles.");

  static final List<String> NEXT_STEPS_REFUNDED =
      List.of(
          "O reembolso foi registrado no valor informado acima.",
          "Se tiver dúvidas sobre o crédito, responda este e-mail.");

  private RefundCopy() {}
}
