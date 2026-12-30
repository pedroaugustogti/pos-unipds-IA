package com.acme.ecommerce.mcp.refund.approval;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.email.support.shared.format.OrderMoneyFormat;
import com.acme.ecommerce.mcp.email.support.shared.html.HtmlEscaper;
import com.acme.lab.email.delivery.EmailDeliveryGateway;
import com.acme.lab.email.delivery.EmailDeliveryRequest;
import com.acme.lab.email.delivery.EmailDeliveryResult;
import com.acme.lab.email.delivery.EmailDeliverySettings;
import com.acme.lab.email.delivery.MimeHeaders;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Aviso padrão ao cliente depois que o reembolso aprovado foi executado. Texto e template fixos, sem
 * geração por modelo. Só considera enviado com confirmação do Cloudflare.
 */
@Component
public class RefundExecutedNotifier {

  static final String TEMPLATE = "templates/email/html/support/refund/refund-executed.html";

  private final EmailDeliveryGateway gateway;
  private final RefundApprovalProperties properties;
  private final AcmeMcpProperties mcp;

  public RefundExecutedNotifier(
      EmailDeliveryGateway gateway, RefundApprovalProperties properties, AcmeMcpProperties mcp) {
    this.gateway = gateway;
    this.properties = properties;
    this.mcp = mcp;
  }

  /** Envia ao cliente. Retorna o message id do Cloudflare. */
  public String send(String claimantEmail, UUID requestId, String orderNumber, long amountCents, String currency)
      throws Exception {
    String html = render(orderNumber, amountCents, currency);
    String subject = "Reembolso realizado — pedido " + orderNumber;
    String text =
        "Seu reembolso referente ao pedido " + orderNumber + " foi realizado, no valor de "
            + OrderMoneyFormat.format(amountCents, currency) + ".\n\n"
            + "O valor será devolvido pela mesma forma de pagamento usada na compra. Se tiver dúvidas, "
            + "responda este e-mail.\n";
    EmailDeliveryResult result =
        gateway.deliver(
            new EmailDeliveryRequest(
                claimantEmail,
                subject,
                text,
                html,
                new MimeHeaders(null, null, requestId.toString(), "refund-executed")));
    if (!EmailDeliverySettings.PROVIDER_CLOUDFLARE.equals(result.provider()) || result.fallback()) {
      throw new IllegalStateException(
          "envio não confirmado pelo Cloudflare (provider=" + result.provider() + ", fallback="
              + result.fallbackReason() + ")");
    }
    return result.messageId();
  }

  String render(String orderNumber, long amountCents, String currency) throws Exception {
    String template = new ClassPathResource(TEMPLATE).getContentAsString(StandardCharsets.UTF_8);
    return template
        .replace("{{store_name}}", HtmlEscaper.escape(properties.storeName()))
        .replace("{{order_number}}", HtmlEscaper.escape(orderNumber))
        .replace("{{amount}}", HtmlEscaper.escape(OrderMoneyFormat.format(amountCents, currency)))
        .replace("{{support_email}}", HtmlEscaper.escape(mcp.emailFrom()));
  }
}
