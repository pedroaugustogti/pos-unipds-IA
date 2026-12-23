package com.acme.ecommerce.mcp.email.support.shared.label;

import com.acme.ecommerce.mcp.email.common.format.TemplateText;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum OrderStatusLabel {
  NEW("new", "Novo (recebido)"),
  PROCESSING("processing", "Em processamento"),
  COMPLETED("completed", "Concluído"),
  CANCELED("canceled", "Cancelado"),
  CANCELLED("cancelled", "Cancelado"),
  CLOSED("closed", "Encerrado");

  private static final String DEFAULT = "Em andamento";
  private static final Map<String, OrderStatusLabel> BY_TOKEN =
      Arrays.stream(values())
          .collect(
              Collectors.toUnmodifiableMap(
                  e -> e.token, Function.identity(), (a, b) -> a));

  private final String token;
  private final String label;

  OrderStatusLabel(String token, String label) {
    this.token = token;
    this.label = label;
  }

  public static String humanize(String raw) {
    if (raw == null) {
      return DEFAULT;
    }
    String norm = TemplateText.normalizeToken(raw);
    OrderStatusLabel mapped = BY_TOKEN.get(norm);
    return mapped != null ? mapped.label : raw;
  }
}