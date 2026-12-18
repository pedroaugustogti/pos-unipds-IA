package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TriageIds(
    List<String> replyIds,
    String orderId,
    String customerId,
    String fromEmail,
    String messageId,
    String subject) {}