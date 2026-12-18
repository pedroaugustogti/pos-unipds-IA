package com.acme.lab.caseflow.dto;

/** Valores de {@code outcome} no JSON final do lead ({@code prompts/lead.md}). */
public enum LeadOutcome {
  auto_refund,
  hitl_pending,
  no_refund,
  needs_info,
  denied
}