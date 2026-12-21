package com.acme.ecommerce.mcp.email.support.enrich.label;

import com.acme.ecommerce.mcp.email.support.enrich.SupportText;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum RefundStatusLabel {
  REFUNDED("refunded", "Reembolso concluído"),
  PARTIALLY_REFUNDED("partially_refunded", "Reembolso parcial registrado");

  private static final String DEFAULT = "Sem reembolso registrado — em análise pelo suporte";
  private static final String UNKNOWN = "Em análise";
  private static final Map<String, RefundStatusLabel> BY_TOKEN =
      Arrays.stream(values())
          .collect(Collectors.toUnmodifiableMap(RefundStatusLabel::token, Function.identity()));

  private final String token;
  private final String label;

  RefundStatusLabel(String token, String label) {
    this.token = token;
    this.label = label;
  }

  private String token() {
    return token;
  }

  public static String humanize(String paymentStatusRaw) {
    if (paymentStatusRaw == null) {
      return UNKNOWN;
    }
    RefundStatusLabel mapped = BY_TOKEN.get(SupportText.normalizeToken(paymentStatusRaw));
    return mapped != null ? mapped.label : DEFAULT;
  }
}