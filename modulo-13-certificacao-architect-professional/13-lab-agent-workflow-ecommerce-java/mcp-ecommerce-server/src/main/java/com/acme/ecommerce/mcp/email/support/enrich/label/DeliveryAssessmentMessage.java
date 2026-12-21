package com.acme.ecommerce.mcp.email.support.enrich.label;

import com.acme.ecommerce.mcp.email.support.enrich.SupportText;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum DeliveryAssessmentMessage {
  DELIVERED("delivered", false, "Pedido consta como entregue no registro da loja."),
  SHIPPED(
      "shipped",
      true,
      "Envio já despachado; prazo estimado de até %d dias úteis após a postagem."),
  CANCELED(
      "canceled",
      false,
      "Envio cancelado no sistema; nossa equipe pode orientar próximos passos."),
  CANCELLED(
      "cancelled",
      false,
      "Envio cancelado no sistema; nossa equipe pode orientar próximos passos."),
  DEFAULT(
      "",
      true,
      "Pedido em preparação ou aguardando despacho, dentro do SLA de entrega de %d dias úteis.");

  private static final Map<String, DeliveryAssessmentMessage> BY_SHIPMENT_TOKEN =
      Arrays.stream(values())
          .filter(e -> !e.shipmentToken.isEmpty())
          .collect(Collectors.toUnmodifiableMap(e -> e.shipmentToken, Function.identity()));

  private final String shipmentToken;
  private final boolean slaInMessage;
  private final String pattern;

  DeliveryAssessmentMessage(String shipmentToken, boolean slaInMessage, String pattern) {
    this.shipmentToken = shipmentToken;
    this.slaInMessage = slaInMessage;
    this.pattern = pattern;
  }

  String format(int slaDays) {
    return slaInMessage ? String.format(pattern, slaDays) : pattern;
  }

  public static String forShipment(String rawShipment, int slaDays) {
    String norm = SupportText.normalizeToken(rawShipment);
    return BY_SHIPMENT_TOKEN.getOrDefault(norm, DEFAULT).format(slaDays);
  }
}