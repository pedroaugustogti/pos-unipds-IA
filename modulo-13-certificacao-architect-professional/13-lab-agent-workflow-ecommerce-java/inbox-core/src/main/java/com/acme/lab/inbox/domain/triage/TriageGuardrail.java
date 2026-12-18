package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TriageGuardrail(
    String name, boolean blocked, List<TriageGuardrailMatch> matches, int scannedChars) {}