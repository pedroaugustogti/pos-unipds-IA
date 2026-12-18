package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TriageGuardrailMatch(String id, String rule, String excerpt) {}