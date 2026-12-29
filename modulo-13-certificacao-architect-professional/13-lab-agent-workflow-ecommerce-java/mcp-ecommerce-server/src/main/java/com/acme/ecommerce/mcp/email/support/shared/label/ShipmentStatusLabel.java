package com.acme.ecommerce.mcp.email.support.shared.label;

import com.acme.ecommerce.mcp.email.common.format.TemplateText;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum ShipmentStatusLabel {
  DELIVERED("delivered", "Entregue"),
  SHIPPED("shipped", "Enviado / em trânsito"),
  PENDING("pending", "Aguardando despacho"),
  UNFULFILLED("unfulfilled", "Aguardando despacho"),
  CANCELED("canceled", "Cancelado"),
  CANCELLED("cancelled", "Cancelado");

  private static final String DEFAULT = "Aguardando atualização";
  private static final Set<ShipmentStatusLabel> AWAITING_DISPATCH =
      EnumSet.of(PENDING, UNFULFILLED);
  private static final Map<String, ShipmentStatusLabel> BY_TOKEN =
      Arrays.stream(values())
          .collect(
              Collectors.toUnmodifiableMap(
                  e -> e.token, Function.identity(), (a, b) -> a));

  private final String token;
  private final String label;

  ShipmentStatusLabel(String token, String label) {
    this.token = token;
    this.label = label;
  }

  public static String humanize(String raw) {
    if (raw == null) {
      return DEFAULT;
    }
    ShipmentStatusLabel mapped = BY_TOKEN.get(TemplateText.normalizeToken(raw));
    return mapped != null ? mapped.label : raw;
  }

  /** Pedido ainda não despachado (pending / unfulfilled). */
  public static boolean isAwaitingDispatch(String raw) {
    return raw != null
        && AWAITING_DISPATCH.contains(BY_TOKEN.get(TemplateText.normalizeToken(raw)));
  }
}
