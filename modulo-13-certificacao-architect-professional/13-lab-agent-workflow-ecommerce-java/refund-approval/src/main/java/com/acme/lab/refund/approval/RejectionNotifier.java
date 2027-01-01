package com.acme.lab.refund.approval;

import com.acme.lab.email.delivery.EmailDeliveryGateway;
import com.acme.lab.email.delivery.EmailDeliveryRequest;
import com.acme.lab.email.delivery.EmailDeliveryResult;
import com.acme.lab.email.delivery.EmailDeliverySettings;
import com.acme.lab.email.delivery.MimeHeaders;
import com.acme.lab.refund.approval.ApprovalRepository.Recipient;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Aviso ao cliente quando a recusa é gravada. Uma vez por solicitação: a reserva em email_send_idempotency
 * (chave {@code refund-rejected:<id>}) entra antes do envio e recebe o status final depois. Só conta como enviado com
 * confirmação do Cloudflare. Falha aqui não desfaz a recusa, que já está gravada; fica registrada como {@code failed}
 * e não é reenviada sozinha. O e-mail do cliente não vai para log nem para o resultado gravado.
 */
@Component
class RejectionNotifier {

  private static final Logger log = LoggerFactory.getLogger(RejectionNotifier.class);

  static final String STATUS_SENT = "sent";
  static final String STATUS_FAILED = "failed";

  private final EmailDeliveryGateway gateway;
  private final ApprovalRepository repository;
  private final String storeName;

  RejectionNotifier(
      EmailDeliveryGateway gateway,
      ApprovalRepository repository,
      @Value("${acme.refund-approval.store-name:Acme Commerce}") String storeName) {
    this.gateway = gateway;
    this.repository = repository;
    this.storeName = storeName;
  }

  void notifyRejected(UUID requestId, String orderNumber, String reason) {
    String key = "refund-rejected:" + requestId;
    if (!repository.claimSend(key, RejectionEmail.TEMPLATE_ID, orderNumber)) {
      log.info("refund_rejection_email_skipped request={} reason=already_recorded", requestId);
      return;
    }
    String code = null;
    try {
      Recipient recipient = repository.findRecipient(requestId).orElse(null);
      if (recipient == null || recipient.email() == null || recipient.email().isBlank()) {
        code = "sem_destinatario";
        throw new IllegalStateException(code);
      }
      EmailDeliveryResult result =
          gateway.deliver(
              new EmailDeliveryRequest(
                  recipient.email(),
                  RejectionEmail.subject(orderNumber),
                  RejectionEmail.text(storeName, orderNumber, recipient.amountCents(), recipient.currency(), reason),
                  RejectionEmail.html(
                      storeName, orderNumber, recipient.amountCents(), recipient.currency(), reason),
                  new MimeHeaders(null, null, requestId.toString(), RejectionEmail.TEMPLATE_ID)));
      if (!EmailDeliverySettings.PROVIDER_CLOUDFLARE.equals(result.provider()) || result.fallback()) {
        code = "envio_nao_confirmado";
        throw new IllegalStateException(code);
      }
      repository.finishSend(key, STATUS_SENT, json(result.provider(), result.messageId(), null));
      log.info("refund_rejection_email_sent request={} provider={}", requestId, result.provider());
    } catch (Exception e) {
      String error = code != null ? code : e.getClass().getSimpleName();
      repository.finishSend(key, STATUS_FAILED, json(null, null, error));
      log.error("refund_rejection_email_failed request={} error={}", requestId, error);
    }
  }

  /** JSON pequeno para o resultado do envio. Só traz ids e códigos, nunca o e-mail do cliente. */
  static String json(String provider, String messageId, String error) {
    StringBuilder sb = new StringBuilder("{");
    append(sb, "provider", provider);
    append(sb, "messageId", messageId);
    append(sb, "error", error);
    if (sb.charAt(sb.length() - 1) == ',') {
      sb.setLength(sb.length() - 1);
    }
    return sb.append('}').toString();
  }

  private static void append(StringBuilder sb, String name, String value) {
    if (value == null) {
      return;
    }
    sb.append('"').append(name).append("\":\"")
        .append(value.replace("\\", "\\\\").replace("\"", "\\\"")).append("\",");
  }
}
