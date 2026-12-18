package com.acme.lab.caseflow.dto;

import com.acme.lab.caseflow.LeadResult;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Schema do bloco {@code ```json} que o lead deve emitir ao encerrar o caso.
 *
 * <pre>
 * {"outcome": "...", "order_id": ..., "refund_id": ..., "amount_cents": ..., "reply_drafted": ...}
 * </pre>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LeadCaseResultDto(
    @JsonProperty("outcome") LeadOutcome outcome,
    @JsonProperty("order_id") String orderId,
    @JsonProperty("refund_id") String refundId,
    @JsonProperty("amount_cents") Long amountCents,
    @JsonProperty("reply_drafted") Boolean replyDrafted) {

  /** Campos obrigatórios do harness (paridade {@code sdk/src/run-case.ts}). */
  public boolean isSchemaValid() {
    return outcome != null && replyDrafted != null;
  }

  public LeadResult toLeadResult() {
    if (!isSchemaValid()) {
      return null;
    }
    return new LeadResult(
        outcome, orderId, refundId, amountCents, replyDrafted.booleanValue());
  }
}