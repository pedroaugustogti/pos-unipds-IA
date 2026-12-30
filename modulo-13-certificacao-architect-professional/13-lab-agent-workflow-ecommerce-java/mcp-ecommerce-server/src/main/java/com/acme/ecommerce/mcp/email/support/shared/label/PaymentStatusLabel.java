package com.acme.ecommerce.mcp.email.support.shared.label;

import com.acme.ecommerce.mcp.email.common.format.TemplateText;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum PaymentStatusLabel {
  PAID("paid", "Pago / capturado"),
  CAPTURED("captured", "Pago / capturado"),
  PENDING("pending", "Pendente"),
  PROCESSING("processing", "Pendente"),
  COD_PENDING("cod_pending", "Pendente"),
  FAILED("failed", "Falhou"),
  REFUNDED("refunded", "Reembolsado"),
  PARTIALLY_REFUNDED("partially_refunded", "Parcialmente reembolsado"),
  STRIPE_REFUNDED("stripe_refunded", "Reembolsado"),
  STRIPE_PARTIALLY_REFUNDED("stripe_partial_refunded", "Parcialmente reembolsado");

  private static final String DEFAULT = "Em análise";
  private static final Set<PaymentStatusLabel> AWAITING_CONFIRMATION =
      EnumSet.of(PENDING, PROCESSING, COD_PENDING);
  private static final Map<String, PaymentStatusLabel> BY_TOKEN =
      Arrays.stream(values())
          .collect(
              Collectors.toUnmodifiableMap(
                  e -> e.token, Function.identity(), (a, b) -> a));

  private final String token;
  private final String label;

  PaymentStatusLabel(String token, String label) {
    this.token = token;
    this.label = label;
  }

  public static String humanize(String raw) {
    if (raw == null) {
      return DEFAULT;
    }
    PaymentStatusLabel mapped = BY_TOKEN.get(TemplateText.normalizeToken(raw));
    return mapped != null ? mapped.label : raw;
  }

  /** Pagamento ainda não confirmado (pending / processing / cod_pending). */
  public static boolean isAwaitingConfirmation(String raw) {
    return raw != null
        && AWAITING_CONFIRMATION.contains(BY_TOKEN.get(TemplateText.normalizeToken(raw)));
  }
}
