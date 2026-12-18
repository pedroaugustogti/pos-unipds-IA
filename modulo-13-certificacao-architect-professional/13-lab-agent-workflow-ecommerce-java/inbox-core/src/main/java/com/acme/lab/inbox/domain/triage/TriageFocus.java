package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TriageFocus(String kind, String id, String preview, String createdAt) {}