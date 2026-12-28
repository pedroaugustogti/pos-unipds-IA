package com.acme.ecommerce.mcp.email.typed.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.acme.ecommerce.mcp.cancel.email.ShipmentCanceledEmailHelper;
import com.acme.ecommerce.mcp.delivery.email.ShipmentDeliveredEmailHelper;
import com.acme.ecommerce.mcp.delivery.email.SupportDeliveryEmailHelper;
import com.acme.ecommerce.mcp.payments.email.PaymentIdentifiedEmailHelper;
import com.acme.ecommerce.mcp.payments.email.SupportPaymentEmailHelper;
import com.acme.ecommerce.mcp.purchase.email.PurchaseConfirmationEmailHelper;
import com.acme.ecommerce.mcp.refund.email.PaymentRefundedEmailHelper;
import com.acme.ecommerce.mcp.refund.email.SupportRefundEmailHelper;
import com.acme.ecommerce.mcp.shipped.email.ShipmentShippedEmailHelper;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class EmailTemplateTypedTest {

  @Test
  void everyTemplateTypeLoadsFromClasspath() {
    for (EmailTemplateType type : EmailTemplateType.values()) {
      assertFalse(EmailTemplateLoader.load(type).isBlank(), type.name());
    }
  }

  @Test
  void everyPlaceholderInTemplateHasAParameterInItsDto() {
    assertCovers(
        EmailTemplateType.PURCHASE_CONFIRMATION,
        new PurchaseConfirmationEmailHelper().populate(Map.of()));
    assertCovers(
        EmailTemplateType.SHIPMENT_SHIPPED, new ShipmentShippedEmailHelper().populate(Map.of()));
    assertCovers(
        EmailTemplateType.SHIPMENT_DELIVERED,
        new ShipmentDeliveredEmailHelper().populate(Map.of()));
    assertCovers(
        EmailTemplateType.SHIPMENT_CANCELED, new ShipmentCanceledEmailHelper().populate(Map.of()));
    assertCovers(
        EmailTemplateType.PAYMENT_IDENTIFIED,
        new PaymentIdentifiedEmailHelper().populate(Map.of()));
    assertCovers(
        EmailTemplateType.PAYMENT_REFUNDED, new PaymentRefundedEmailHelper().populate(Map.of()));
    assertCovers(EmailTemplateType.SUPPORT_REFUND, new SupportRefundEmailHelper().populate(Map.of()));
    assertCovers(
        EmailTemplateType.SUPPORT_DELIVERY, new SupportDeliveryEmailHelper().populate(Map.of()));
    assertCovers(EmailTemplateType.SUPPORT_PAYMENT, new SupportPaymentEmailHelper().populate(Map.of()));
  }

  @Test
  void escapedAndRawPlaceholdersAreRenderedAsExpected() {
    EmailTemplateParams params =
        new EmailTemplateParams() {
          @Override
          public Map<String, String> placeholders() {
            return Map.of("order_number", "<A&B>");
          }

          @Override
          public Map<String, String> rawPlaceholders() {
            return Map.of("items_html", "<tr></tr>");
          }
        };
    assertEquals(
        "Pedido &lt;A&amp;B&gt; <tr></tr>",
        EmailTemplateUtil.render("Pedido {{order_number}} {{{items_html}}}", params, true));
    assertEquals("Pedido <A&B>", EmailTemplateUtil.render("Pedido {{order_number}}", params, false));
  }

  private static void assertCovers(EmailTemplateType type, EmailTemplateParams params) {
    Set<String> keys = new HashSet<>(params.placeholders().keySet());
    keys.addAll(params.rawPlaceholders().keySet());
    Matcher matcher =
        Pattern.compile("\\{\\{\\{?\\s*([a-zA-Z0-9_.-]+)").matcher(EmailTemplateLoader.load(type));
    while (matcher.find()) {
      assertTrue(keys.contains(matcher.group(1)), type + " sem parâmetro " + matcher.group(1));
    }
  }
}
