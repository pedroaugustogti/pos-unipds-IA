package com.acme.ecommerce.mcp.email.support.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import com.acme.ecommerce.mcp.email.support.delivery.DeliveryCopy;
import com.acme.ecommerce.mcp.email.support.delivery.DeliverySupportTemplateEnrichment;
import com.acme.ecommerce.mcp.email.support.delivery.DeliveryTemplateVar;
import com.acme.ecommerce.mcp.email.support.payment.PaymentSnapshotResolver;
import com.acme.ecommerce.mcp.email.support.payment.PaymentSupportTemplateEnrichment;
import com.acme.ecommerce.mcp.email.support.payment.PaymentTemplateVar;
import com.acme.ecommerce.mcp.email.support.refund.RefundCopy;
import com.acme.ecommerce.mcp.email.support.refund.RefundSupportTemplateEnrichment;
import com.acme.ecommerce.mcp.email.support.refund.RefundTemplateVar;
import com.acme.ecommerce.mcp.email.support.refund.RefundTransactionTotals;
import com.acme.ecommerce.mcp.email.support.shared.html.OrderContextMessageBuilder;
import com.acme.ecommerce.mcp.email.support.shared.html.OrderItemsTableHtmlBuilder;
import com.acme.ecommerce.mcp.email.support.shared.order.OrderSummaryTableEnricher;
import com.acme.ecommerce.mcp.email.support.shared.order.OrderSummaryTemplateVar;
import com.acme.ecommerce.mcp.email.support.shared.order.OrderOwnershipGate;
import com.acme.ecommerce.mcp.email.support.shared.order.SharedCustomerFieldsEnricher;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.payments.service.PaymentVerificationService;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderLineItem;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.PaymentVerification;
import com.acme.ecommerce.mcp.purchase.service.PurchaseOrderService;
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

  @Mock private PurchaseOrderService orders;
  @Mock private PaymentVerificationService payments;
  @Mock private AcmeMcpProperties properties;

  private SupportTemplateVarsEnricher enricher;

  @BeforeEach
  void setUp() {
    OrderItemsTableHtmlBuilder itemsTable = new OrderItemsTableHtmlBuilder();
    OrderContextMessageBuilder contextMessage = new OrderContextMessageBuilder();
    OrderSummaryTableEnricher orderSummary = new OrderSummaryTableEnricher(itemsTable);
    enricher =
        new SupportTemplateVarsEnricher(
            orders,
            properties,
            new OrderOwnershipGate(),
            new SharedCustomerFieldsEnricher(),
            List.of(
                new DeliverySupportTemplateEnrichment(orderSummary),
                new PaymentSupportTemplateEnrichment(
                    new PaymentSnapshotResolver(payments), contextMessage),
                new RefundSupportTemplateEnrichment(new RefundTransactionTotals(), orderSummary)));
  }

  @Test
  void fillsDeliveryFieldsFromOrderLookup() {
    Mockito.when(properties.deliverySlaDays()).thenReturn(7);
    when(orders.findOrderDetail("10001")).thenReturn(Optional.of(sampleOrder("pending")));

    Map<String, Object> in = new LinkedHashMap<>();
    in.put(TemplateVar.CASE_ID.key(), "case-1");
    in.put(TemplateVar.ORDER_NUMBER.key(), "10001");

    Map<String, Object> out =
        enricher.enrich(EmailTemplateType.SUPPORT_DELIVERY.templateId(), in, "cliente@example.com");

    assertThat(out.get(TemplateVar.CUSTOMER_NAME.key())).isEqualTo("Maria");
    assertThat(out.get(DeliveryTemplateVar.SHIPMENT_STATUS)).isEqualTo("Aguardando despacho");
    assertThat(out.get(DeliveryTemplateVar.SLA_DAYS)).isEqualTo("7");
    assertThat(out.get(DeliveryTemplateVar.TRACKING_CODE)).isEqualTo(DeliveryCopy.TRACKING_UNAVAILABLE);
    assertThat(out.get(DeliveryTemplateVar.ASSESSMENT)).asString().contains("SLA");
    assertThat(out.get(OrderSummaryTemplateVar.ORDER_STATUS)).isEqualTo("Em processamento");
    assertThat(out.get(OrderSummaryTemplateVar.ORDER_PAYMENT_STATUS)).isEqualTo("Pago / capturado");
    assertThat(out.get(OrderSummaryTemplateVar.ORDER_TOTAL)).asString().contains("150");
    assertThat(out.get(OrderSummaryTemplateVar.ORDER_ITEMS_ROWS)).asString().contains("Produto A");
    verify(orders).findOrderDetail("10001");
  }

  @Test
  void humanizesNewOrderStatus() {
    Mockito.when(properties.deliverySlaDays()).thenReturn(7);
    when(orders.findOrderDetail("10001"))
        .thenReturn(Optional.of(sampleOrder("pending", "new", "cod_pending")));

    Map<String, Object> in = new LinkedHashMap<>();
    in.put(TemplateVar.ORDER_NUMBER.key(), "10001");
    in.put(TemplateVar.CASE_ID.key(), "c");

    Map<String, Object> out =
        enricher.enrich(EmailTemplateType.SUPPORT_DELIVERY.templateId(), in, "cliente@example.com");

    assertThat(out.get(OrderSummaryTemplateVar.ORDER_STATUS)).isEqualTo("Novo (recebido)");
  }

  @Test
  void skipsEnrichWhenRecipientDoesNotOwnOrder() {
    when(orders.findOrderDetail("10001")).thenReturn(Optional.of(sampleOrder("pending")));

    Map<String, Object> in = new LinkedHashMap<>();
    in.put(TemplateVar.ORDER_NUMBER.key(), "10001");
    in.put(TemplateVar.CASE_ID.key(), "x");

    Map<String, Object> out =
        enricher.enrich(EmailTemplateType.SUPPORT_DELIVERY.templateId(), in, "outro@example.com");

    assertThat(out.get(TemplateVar.CUSTOMER_NAME.key())).isNull();
    assertThat(out.get(DeliveryTemplateVar.SHIPMENT_STATUS)).isNull();
  }

  @Test
  void fillsPaymentFromVerifyPayment() {
    when(orders.findOrderDetail("10001")).thenReturn(Optional.of(sampleOrder("pending")));
    when(payments.verifyPaymentView(eq("10001"), anyString()))
        .thenReturn(
            new PaymentVerification(
                "pay-1",
                "10001",
                "uuid-1",
                "captured",
                15000L,
                "BRL",
                "card",
                "Cartão",
                "paid",
                "TX-9",
                List.of()));

    Map<String, Object> in = new LinkedHashMap<>();
    in.put(TemplateVar.ORDER_NUMBER.key(), "10001");
    in.put(TemplateVar.CASE_ID.key(), "c");

    Map<String, Object> out =
        enricher.enrich(EmailTemplateType.SUPPORT_PAYMENT.templateId(), in, "cliente@example.com");

    assertThat(out.get(PaymentTemplateVar.PAYMENT_STATUS)).isEqualTo("Pago / capturado");
    assertThat(out.get(PaymentTemplateVar.PAYMENT_AMOUNT)).asString().contains("150");
    assertThat(out.get(PaymentTemplateVar.PAYMENT_TRANSACTION_ID)).isEqualTo("TX-9");
  }

  @Test
  void fillsRefundBoxAndOrderSummaryWithoutContextParagraph() {
    when(orders.findOrderDetail("10001"))
        .thenReturn(Optional.of(sampleOrder("pending", "new", "cod_pending")));

    Map<String, Object> in = new LinkedHashMap<>();
    in.put(TemplateVar.ORDER_NUMBER.key(), "10001");
    in.put(TemplateVar.CASE_ID.key(), "c");

    Map<String, Object> out =
        enricher.enrich(EmailTemplateType.SUPPORT_REFUND.templateId(), in, "cliente@example.com");

    assertThat(out.get(RefundTemplateVar.REFUND_AMOUNT)).isEqualTo(RefundCopy.AMOUNT_PENDING_REVIEW);
    assertThat(out.get(OrderSummaryTemplateVar.ORDER_STATUS)).isEqualTo("Novo (recebido)");
    assertThat(out.get(OrderSummaryTemplateVar.ORDER_SHIPMENT_STATUS)).isEqualTo("Aguardando despacho");
    assertThat(out.get(OrderSummaryTemplateVar.ORDER_TOTAL)).asString().contains("150");
    assertThat(out.get(OrderSummaryTemplateVar.ORDER_ITEMS_ROWS)).asString().contains("Produto B");
    assertThat(out.get(TemplateVar.SUPPORT_MESSAGE.key())).isNull();
    assertThat(out.get(RefundTemplateVar.REFUND_NOTICE_HTML))
        .asString()
        .contains("ainda não foi despachado e o pagamento ainda não foi confirmado");
    assertThat(out.get(RefundTemplateVar.REFUND_NEXT_STEPS_HTML))
        .asString()
        .contains("<ol")
        .contains("neste mesmo fio");
  }

  @Test
  void refundOmitsNoticeWhenOrderWasDelivered() {
    when(orders.findOrderDetail("10001"))
        .thenReturn(Optional.of(sampleOrder("delivered", "completed", "paid")));

    Map<String, Object> out =
        enricher.enrich(
            EmailTemplateType.SUPPORT_REFUND.templateId(), refundInput(), "cliente@example.com");

    assertThat(out.get(RefundTemplateVar.REFUND_NOTICE_HTML)).isNull();
  }

  @Test
  void keepsReasonSummarizedByAgent() {
    when(orders.findOrderDetail("10001")).thenReturn(Optional.of(sampleOrder("delivered")));
    Map<String, Object> in = refundInput();
    in.put(RefundTemplateVar.REFUND_REASON, "Tampa com defeito, vazando");

    Map<String, Object> out =
        enricher.enrich(EmailTemplateType.SUPPORT_REFUND.templateId(), in, "cliente@example.com");

    assertThat(out.get(RefundTemplateVar.REFUND_REASON)).isEqualTo("Tampa com defeito, vazando");
  }

  @Test
  void dropsRawHtmlSentByAgentEvenWithoutEnrichment() {
    when(orders.findOrderDetail("10001")).thenReturn(Optional.of(sampleOrder("pending")));
    Map<String, Object> in = refundInput();
    in.put(RefundTemplateVar.REFUND_NOTICE_HTML, "<a href=\"https://x\">clique</a>");
    in.put(OrderSummaryTemplateVar.ORDER_ITEMS_ROWS, "<script>x</script>");

    Map<String, Object> out =
        enricher.enrich(EmailTemplateType.SUPPORT_REFUND.templateId(), in, "outro@example.com");

    assertThat(out).doesNotContainKeys(
        RefundTemplateVar.REFUND_NOTICE_HTML, OrderSummaryTemplateVar.ORDER_ITEMS_ROWS);
  }

  private static Map<String, Object> refundInput() {
    Map<String, Object> in = new LinkedHashMap<>();
    in.put(TemplateVar.ORDER_NUMBER.key(), "10001");
    in.put(TemplateVar.CASE_ID.key(), "c");
    return in;
  }

  private static OrderDetail sampleOrder(String shipmentStatus) {
    return sampleOrder(shipmentStatus, "processing", "paid");
  }

  private static OrderDetail sampleOrder(
      String shipmentStatus, String status, String paymentStatus) {
    return new OrderDetail(
        "1",
        "10001",
        "10001",
        "uuid-1",
        "10",
        "cliente@example.com",
        "Maria Silva",
        status,
        paymentStatus,
        shipmentStatus,
        "BRL",
        150.0,
        15000L,
        "card",
        "Cartão",
        List.of(
            new OrderLineItem("SKU-A", "Produto A", 2, 5000L, 10000L, null),
            new OrderLineItem("SKU-B", "Produto B", 1, 5000L, 5000L, null)),
        List.of(),
        null,
        null);
  }
}
