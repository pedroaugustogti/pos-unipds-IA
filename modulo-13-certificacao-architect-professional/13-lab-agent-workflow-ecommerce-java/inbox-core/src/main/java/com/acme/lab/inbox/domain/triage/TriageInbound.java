package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TriageInbound(
    boolean live, boolean synthetic, String messageId, String fromEmail, String subject) {}