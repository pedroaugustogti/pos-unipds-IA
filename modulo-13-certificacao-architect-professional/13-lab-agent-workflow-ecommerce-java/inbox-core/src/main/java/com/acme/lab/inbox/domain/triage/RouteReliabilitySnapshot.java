package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RouteReliabilitySnapshot(
    double avg, @JsonProperty("upgrade_flag") boolean upgradeFlag, String channel) {}