package com.acme.ecommerce.mcp.email.support.enrich;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.domain.EvershopOrderService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SupportTemplateVarsEnricherTest {

  @Mock private EvershopOrderService orders;
  @Mock private AcmeMcpProperties properties;

  private SupportTemplateVarsEnricher enricher;

  @BeforeEach
  void setUp() {
    enricher =
        new SupportTemplateVarsEnricher(
            orders,
            properties,
            List.of(
                new DeliverySupportTemplateEnrichment(),
                new PaymentSupportTemplateEnrichment(),
                new RefundSupportTemplateEnrichment()));
  }

  @Test
  void fillsDeliveryFieldsFromOrderLookup() {
    Mockito.when(properties.deliverySlaDays()).thenReturn(7);
    Map<String, Object> order = sampleOrder("pending");
    when(orders.findOrder("10001")).thenReturn(Optional.of(order));

    Map<String, Object> in = new LinkedHashMap<>();
    in.put("case_id", "case-1");
    in.put("order_number", "10001");

    Map<String, Object> out =
        enricher.enrich("support-delivery", in, "cliente@example.com");

    assertThat(out.get("customer_name")).isEqualTo("Maria");
    assertThat(out.get("shipment_status")).isEqualTo("Aguardando despacho");
    assertThat(out.get("sla_days")).isEqualTo("7");
    assertThat(out.get("tracking_code")).isEqualTo("Ainda não disponível");
    assertThat(out.get("assessment")).asString().contains("SLA");
    assertThat(out.get("order_status")).isEqualTo("Em processamento");
    assertThat(out.get("order_payment_status")).isEqualTo("Pago / capturado");
    assertThat(out.get("order_total")).asString().contains("150");
    assertThat(out.get("order_items_rows")).asString().contains("Produto A");
    verify(orders).findOrder("10001");
  }

  @Test
  void humanizesNewOrderStatus() {
    Mockito.when(properties.deliverySlaDays()).thenReturn(7);
    Map<String, Object> order = sampleOrder("pending");
    order.put("status", "new");
    order.put("payment_status", "cod_pending");
    when(orders.findOrder("10001")).thenReturn(Optional.of(order));

    Map<String, Object> in = new LinkedHashMap<>();
    in.put("order_number", "10001");
    in.put("case_id", "c");

    Map<String, Object> out =
        enricher.enrich("support-delivery", in, "cliente@example.com");

    assertThat(out.get("order_status")).isEqualTo("Novo (recebido)");
  }

  @Test
  void skipsEnrichWhenRecipientDoesNotOwnOrder() {
    when(orders.findOrder("10001")).thenReturn(Optional.of(sampleOrder("pending")));

    Map<String, Object> in = new LinkedHashMap<>();
    in.put("order_number", "10001");
    in.put("case_id", "x");

    Map<String, Object> out = enricher.enrich("support-delivery", in, "outro@example.com");

    assertThat(out.get("customer_name")).isNull();
    assertThat(out.get("shipment_status")).isNull();
  }

  @Test
  void fillsPaymentFromVerifyPayment() {
    when(orders.findOrder("10001")).thenReturn(Optional.of(sampleOrder("pending")));
    Map<String, Object> payment = new LinkedHashMap<>();
    payment.put("status", "captured");
    payment.put("amount_cents", 15000L);
    payment.put("currency", "BRL");
    payment.put("transaction_id", "TX-9");
    when(orders.verifyPayment(eq("10001"), anyString())).thenReturn(payment);

    Map<String, Object> in = new LinkedHashMap<>();
    in.put("order_number", "10001");
    in.put("case_id", "c");

    Map<String, Object> out =
        enricher.enrich("support-payment", in, "cliente@example.com");

    assertThat(out.get("payment_status")).isEqualTo("Pago / capturado");
    assertThat(out.get("payment_amount")).asString().contains("150");
    assertThat(out.get("payment_transaction_id")).isEqualTo("TX-9");
  }

  private static Map<String, Object> sampleOrder(String shipmentStatus) {
    Map<String, Object> order = new LinkedHashMap<>();
    order.put("order_number", "10001");
    order.put("customer_email", "cliente@example.com");
    order.put("customer_full_name", "Maria Silva");
    order.put("status", "processing");
    order.put("payment_status", "paid");
    order.put("shipment_status", shipmentStatus);
    order.put("currency", "BRL");
    order.put("total_cents", 15000L);
    order.put(
        "items",
        List.of(Map.of("name", "Produto A", "qty", 2), Map.of("name", "Produto B", "qty", 1)));
    order.put("payment_method_name", "Cartão");
    order.put("transactions", List.of());
    return order;
  }
}