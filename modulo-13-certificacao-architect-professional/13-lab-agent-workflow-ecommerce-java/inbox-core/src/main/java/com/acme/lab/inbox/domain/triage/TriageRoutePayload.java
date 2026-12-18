package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** JSON {@code route} — campos opcionais conforme canal (router | lead | stub). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TriageRoutePayload(
    String channel,
    Boolean skipped,
    String reason,
    String model,
    String intent,
    Boolean resolved,
    Boolean sendEmailOk,
    List<String> toolsCalled,
    Integer toolRounds,
    String loopSubtype,
    Long durationMs,
    Integer llmTurns,
    UsageTotalSnapshot usageTotal,
    String summary,
    RouteReliabilitySnapshot reliability,
    List<TriageToolInvocation> tools,
    LeadCaseSnapshot lead) {}