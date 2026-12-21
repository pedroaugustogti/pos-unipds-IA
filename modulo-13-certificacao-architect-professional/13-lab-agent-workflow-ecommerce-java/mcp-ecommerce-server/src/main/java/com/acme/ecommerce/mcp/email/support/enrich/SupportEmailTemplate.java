package com.acme.ecommerce.mcp.email.support.enrich;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Templates de reply de suporte — id MCP e variáveis obrigatórias. */
public enum SupportEmailTemplate {
  REFUND(
      "support-refund",
      List.of("refund_status", "refund_amount", "refund_reason", "case_id", "order_number")),
  DELIVERY("support-delivery", List.of("case_id", "order_number")),
  PAYMENT(
      "support-payment", List.of("payment_status", "payment_amount", "case_id", "order_number"));

  private static final Map<String, SupportEmailTemplate> BY_ID =
      Arrays.stream(values())
          .collect(Collectors.toUnmodifiableMap(SupportEmailTemplate::id, Function.identity()));

  private final String id;
  private final List<String> requiredVars;

  SupportEmailTemplate(String id, List<String> requiredVars) {
    this.id = id;
    this.requiredVars = List.copyOf(requiredVars);
  }

  public String id() {
    return id;
  }

  public List<String> requiredVars() {
    return requiredVars;
  }

  public static Optional<SupportEmailTemplate> fromId(String templateId) {
    return Optional.ofNullable(templateId).map(String::trim).filter(s -> !s.isEmpty()).map(BY_ID::get);
  }

  public static Set<String> allIds() {
    return BY_ID.keySet();
  }

  public static Map<String, List<String>> requiredVarsByTemplateId() {
    return Arrays.stream(values())
        .collect(Collectors.toUnmodifiableMap(SupportEmailTemplate::id, SupportEmailTemplate::requiredVars));
  }
}