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
 * Aviso padrão ao cliente quando uma solicitação de reembolso espera pagamento capturado. Texto e template fixos:
 * nenhuma geração por modelo. Só considera enviado com confirmação do Cloudflare.
 */
@Component
public class PaymentNotConfirmedNotifier {

  static final String TEMPLATE = "templates/email/html/support/refund/refund-payment-not-confirmed.html";

  private final EmailDeliveryGateway gateway;
  private final RefundApprovalProperties properties;
  private final AcmeMcpProperties mcp;
  private final PaymentNoticeRepository notices;

  public PaymentNotConfirmedNotifier(
      EmailDeliveryGateway gateway,
      RefundApprovalProperties properties,
      AcmeMcpProperties mcp,
      PaymentNoticeRepository notices) {
    this.gateway = gateway;
    this.properties = properties;
    this.mcp = mcp;
    this.notices = notices;
  }

  /**
   * Envia o aviso uma única vez por caso (email_id), mesmo com reinício ou processamento duplicado. A reserva é
   * gravada antes do envio; se o envio falhar, a reserva é liberada para nova tentativa. Retorna false se o caso já
   * tinha reserva (aviso já enviado ou em andamento).
   */
  public boolean sendOnce(String claimantEmail, UUID emailId, String orderNumber, long amountCents, String currency)
      throws Exception {
    if (emailId == null || !notices.claim(emailId, orderNumber)) {
      return false;
    }
    try {
      send(claimantEmail, emailId, orderNumber, amountCents, currency);
      return true;
    } catch (Exception e) {
      notices.release(emailId);
      throw e;
    }
  }

  /** Envia ao cliente. Retorna o message id do Cloudflare. */
  public String send(String claimantEmail, UUID requestId, String orderNumber, long amountCents, String currency)
      throws Exception {
    String html = render(orderNumber, amountCents, currency);
    String subject = "Atualização da sua solicitação de reembolso — pedido " + orderNumber;
    String text =
        "Recebemos sua solicitação de reembolso referente ao pedido " + orderNumber + ", no valor de "
            + OrderMoneyFormat.format(amountCents, currency) + ".\n\n"
            + "Até o momento não houve a confirmação do pagamento deste pedido, por isso o reembolso ainda não pode "
            + "ser feito. Assim que o pagamento for confirmado, a sua solicitação será analisada novamente.\n";
    EmailDeliveryResult result =
        gateway.deliver(
            new EmailDeliveryRequest(
                claimantEmail,
                subject,
                text,
                html,
                new MimeHeaders(null, null, requestId.toString(), "refund-payment-not-confirmed")));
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
