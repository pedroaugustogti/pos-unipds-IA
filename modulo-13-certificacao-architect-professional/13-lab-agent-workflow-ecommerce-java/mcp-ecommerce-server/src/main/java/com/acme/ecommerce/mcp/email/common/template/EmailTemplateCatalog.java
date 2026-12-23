package com.acme.ecommerce.mcp.email.common.template;

import com.acme.ecommerce.mcp.email.outbound.canceled.CanceledEmailTemplate;
import com.acme.ecommerce.mcp.email.outbound.delivered.DeliveredEmailTemplate;
import com.acme.ecommerce.mcp.email.outbound.identified.IdentifiedEmailTemplate;
import com.acme.ecommerce.mcp.email.outbound.purchase.PurchaseEmailTemplate;
import com.acme.ecommerce.mcp.email.outbound.refunded.RefundedEmailTemplate;
import com.acme.ecommerce.mcp.email.outbound.shipped.ShippedEmailTemplate;
import com.acme.ecommerce.mcp.email.support.delivery.DeliveryEmailTemplate;
import com.acme.ecommerce.mcp.email.support.payment.PaymentEmailTemplate;
import com.acme.ecommerce.mcp.email.support.refund.RefundEmailTemplate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Catálogo dos templates conhecidos: um spec por tipo. */
public final class EmailTemplateCatalog {

  private static final Map<String, EmailTemplateSpec> BY_ID;

  static {
    Map<String, EmailTemplateSpec> specs = new LinkedHashMap<>();
    for (EmailTemplateSpec spec :
        List.of(
            PurchaseEmailTemplate.SPEC,
            ShippedEmailTemplate.SPEC,
            DeliveredEmailTemplate.SPEC,
            CanceledEmailTemplate.SPEC,
            IdentifiedEmailTemplate.SPEC,
            RefundedEmailTemplate.SPEC,
            RefundEmailTemplate.SPEC,
            DeliveryEmailTemplate.SPEC,
            PaymentEmailTemplate.SPEC)) {
      specs.put(spec.id(), spec);
    }
    BY_ID = Map.copyOf(specs);
  }

  private EmailTemplateCatalog() {}

  public static boolean isKnown(String templateId) {
    return spec(templateId) != null;
  }

  public static EmailTemplateSpec spec(String templateId) {
    if (templateId == null) {
      return null;
    }
    return BY_ID.get(templateId.trim());
  }

  public static String htmlRelativePath(String templateId) {
    EmailTemplateSpec spec = spec(templateId);
    return spec != null ? spec.htmlRelativePath() : null;
  }

  public static String subject(String templateId) {
    EmailTemplateSpec spec = spec(templateId);
    return spec != null ? spec.subject() : "";
  }

  public static List<String> requiredVars(String templateId) {
    EmailTemplateSpec spec = spec(templateId);
    return spec != null ? spec.requiredVars() : List.of();
  }

  public static boolean isSupportReply(String templateId) {
    EmailTemplateSpec spec = spec(templateId);
    return spec != null && spec.supportReply();
  }

  public static Set<String> supportReplyIds() {
    return BY_ID.values().stream()
        .filter(EmailTemplateSpec::supportReply)
        .map(EmailTemplateSpec::id)
        .collect(Collectors.toUnmodifiableSet());
  }
}
