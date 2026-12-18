package com.acme.lab.caseflow;

import com.acme.lab.caseflow.dto.LeadOutcome;

/** Resultado estruturado do caso após validação do JSON do lead. */
public record LeadResult(
    LeadOutcome outcome,
    String orderId,
    String refundId,
    Long amountCents,
    boolean replyDrafted) {}