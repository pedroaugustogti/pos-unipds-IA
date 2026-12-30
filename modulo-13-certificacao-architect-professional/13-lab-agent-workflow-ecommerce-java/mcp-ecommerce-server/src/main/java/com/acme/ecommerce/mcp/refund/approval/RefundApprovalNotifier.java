package com.acme.ecommerce.mcp.refund.approval;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.email.support.shared.html.HtmlEscaper;
import com.acme.lab.email.delivery.EmailDeliveryGateway;
import com.acme.lab.email.delivery.EmailDeliveryRequest;
import com.acme.lab.email.delivery.EmailDeliveryResult;
import com.acme.lab.email.delivery.EmailDeliverySettings;
import com.acme.lab.email.delivery.MimeHeaders;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Envia o pedido de aprovação a um destinatário, com o template HTML padrão ({@code support/refund-approval}).
 * Os dois botões (aprovar e recusar) levam à mesma página de confirmação, que traz um token de cada ação.
 * Só considera enviado com confirmação do Cloudflare e nunca com link para localhost.
 */
@Component
public class RefundApprovalNotifier {

  static final String TEMPLATE = "templates/email/html/support/refund-approval/refund-approval.html";
  private static final Pattern LEFTOVER = Pattern.compile("\\{\\{");

  private final EmailDeliveryGateway gateway;
  private final RefundApprovalProperties properties;
  private final AcmeMcpProperties mcp;

  public RefundApprovalNotifier(
      EmailDeliveryGateway gateway, RefundApprovalProperties properties, AcmeMcpProperties mcp) {
    this.gateway = gateway;
    this.properties = properties;
    this.mcp = mcp;
  }

  /** Página de confirmação com os tokens de aprovar e de recusar. Lança se o endereço público for localhost. */
  public String confirmationUrl(UUID requestId, String approveToken, String rejectToken) {
    String base = stripTrailingSlash(properties.publicBaseUrl());
    if (base == null || base.isBlank() || isLocal(base)) {
      throw new IllegalStateException(
          "endereço público da aprovação vazio ou localhost: defina ACME_APPROVAL_PUBLIC_BASE_URL com o domínio do túnel");
    }
    return base + "/approvals/" + requestId + "?a=" + approveToken + "&r=" + rejectToken;
  }

  /** Envia para um destinatário. Retorna o message id do Cloudflare. */
  public String send(RefundApprovalSummary s, UUID requestId, String recipient, String pageUrl) throws Exception {
    String html = render(s, pageUrl);
    String text = plainText(s, pageUrl);
    String subject = "Aprovação de reembolso — pedido " + s.orderNumber();
    EmailDeliveryResult result =
        gateway.deliver(
            new EmailDeliveryRequest(
                recipient,
                subject,
                text,
                html,
                new MimeHeaders(null, null, requestId.toString(), "refund-approval")));
    if (!EmailDeliverySettings.PROVIDER_CLOUDFLARE.equals(result.provider()) || result.fallback()) {
      throw new IllegalStateException(
          "envio não confirmado pelo Cloudflare (provider="
              + result.provider()
              + ", fallback="
              + result.fallbackReason()
              + ")");
    }
    return result.messageId();
  }

  String render(RefundApprovalSummary s, String pageUrl) throws IOException {
    String template = new ClassPathResource(TEMPLATE).getContentAsString(StandardCharsets.UTF_8);
    Map<String, String> escaped = new LinkedHashMap<>();
    escaped.put("store_name", properties.storeName());
    escaped.put("order_number", s.orderNumber());
    escaped.put("amount", s.requestedAmount());
    escaped.put("reason", RefundApprovalLabels.reasonText(s.reasonSummary(), s.reasonId()));
    escaped.put("claimant_masked", s.claimantMasked());
    escaped.put("requested_at", s.requestedAt());
    escaped.put("order_status", s.orderStatus());
    escaped.put("order_payment_status", s.paymentStatus());
    escaped.put("order_shipment_status", s.shipmentStatus());
    escaped.put("order_total", s.orderTotal());
    escaped.put("support_email", mcp.emailFrom());
    // Os dois botões levam à mesma página de confirmação; ela mostra aprovar e recusar, cada um com confirmação.
    escaped.put("approve_url", pageUrl);
    escaped.put("reject_url", pageUrl);

    Map<String, String> raw = new LinkedHashMap<>();
    raw.put("order_items_rows", itemRows(s));
    raw.put("history_rows", historyRows(s));

    String out = template;
    for (Map.Entry<String, String> e : raw.entrySet()) {
      out = out.replace("{{{" + e.getKey() + "}}}", e.getValue());
    }
    for (Map.Entry<String, String> e : escaped.entrySet()) {
      out = out.replace("{{" + e.getKey() + "}}", HtmlEscaper.escape(e.getValue()));
    }
    if (LEFTOVER.matcher(out).find()) {
      throw new IllegalStateException("template de aprovação com placeholder sem valor");
    }
    return out;
  }

  private static String itemRows(RefundApprovalSummary s) {
    StringBuilder sb = new StringBuilder();
    for (RefundApprovalSummary.Item i : s.items()) {
      sb.append("<tr>")
          .append("<td style=\"padding:10px 12px;border-bottom:1px solid #e5e7eb;color:#111827;\">")
          .append(HtmlEscaper.escape(i.name()))
          .append("</td>")
          .append("<td align=\"center\" style=\"padding:10px 12px;border-bottom:1px solid #e5e7eb;color:#111827;\">")
          .append(i.qty())
          .append("</td>")
          .append("<td align=\"right\" style=\"padding:10px 12px;border-bottom:1px solid #e5e7eb;color:#111827;\">")
          .append(HtmlEscaper.escape(i.lineTotal()))
          .append("</td></tr>");
    }
    return sb.toString();
  }

  private static String historyRows(RefundApprovalSummary s) {
    StringBuilder sb = new StringBuilder();
    for (RefundApprovalSummary.History h : s.history()) {
      sb.append("<tr>")
          .append("<td style=\"padding:8px 12px;border-bottom:1px solid #e5e7eb;color:#111827;\">")
          .append(HtmlEscaper.escape(h.at())).append("</td>")
          .append("<td style=\"padding:8px 12px;border-bottom:1px solid #e5e7eb;color:#111827;\">")
          .append(HtmlEscaper.escape(h.status())).append(" · ")
          .append(HtmlEscaper.escape(h.decidedBy())).append("</td>")
          .append("<td align=\"right\" style=\"padding:8px 12px;border-bottom:1px solid #e5e7eb;color:#111827;\">")
          .append(HtmlEscaper.escape(h.amount())).append("</td></tr>");
    }
    if (s.history().isEmpty()) {
      sb.append("<tr><td colspan=\"3\" style=\"padding:8px 12px;color:#6b7280;\">Sem solicitações anteriores.</td></tr>");
    }
    return sb.toString();
  }

  private String plainText(RefundApprovalSummary s, String pageUrl) {
    return """
        Reembolso acima do limite automático — pedido %s
        Valor solicitado: %s
        Motivo: %s
        Cliente: %s
        Recebido em: %s
        Pedido: %s · pagamento: %s · envio: %s · total: %s

        Para aprovar ou recusar, abra o link. A página pede confirmação antes de registrar qualquer decisão:
        %s

        O link é pessoal e cada ação vale uma única vez. Se você não reconhece a solicitação, recuse.
        """
        .formatted(
            s.orderNumber(),
            s.requestedAmount(),
            RefundApprovalLabels.reasonText(s.reasonSummary(), s.reasonId()),
            s.claimantMasked(),
            s.requestedAt(),
            s.orderStatus(),
            s.paymentStatus(),
            s.shipmentStatus(),
            s.orderTotal(),
            pageUrl);
  }

  static boolean isLocal(String url) {
    String lower = url.toLowerCase(Locale.ROOT);
    return lower.contains("://localhost") || lower.contains("://127.0.0.1") || lower.contains("://[::1]")
        || lower.contains("://0.0.0.0");
  }

  private static String stripTrailingSlash(String url) {
    if (url == null) {
      return null;
    }
    return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
  }
}
