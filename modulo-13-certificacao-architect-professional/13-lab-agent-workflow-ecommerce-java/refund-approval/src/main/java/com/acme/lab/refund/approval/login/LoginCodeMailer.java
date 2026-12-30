package com.acme.lab.refund.approval.login;

import com.acme.lab.email.delivery.EmailDeliveryGateway;
import com.acme.lab.email.delivery.EmailDeliveryRequest;
import com.acme.lab.email.delivery.EmailDeliveryResult;
import com.acme.lab.email.delivery.EmailDeliverySettings;
import com.acme.lab.email.delivery.MimeHeaders;
import java.time.Duration;

/** Envio do código ao aprovador (porta). O código não é registrado em log em nenhum ponto. */
interface LoginCodeMailer {

  void send(String recipient, String code, Duration validity) throws Exception;

  /** Envia pelo mesmo transporte do aviso de aprovação, e exige confirmação do Cloudflare. */
  final class Email implements LoginCodeMailer {

    private final EmailDeliveryGateway gateway;

    Email(EmailDeliveryGateway gateway) {
      this.gateway = gateway;
    }

    @Override
    public void send(String recipient, String code, Duration validity) throws Exception {
      long minutes = validity.toMinutes();
      String text =
          "Seu código para aprovar ou recusar reembolsos é "
              + code
              + ".\n\nVálido por "
              + minutes
              + " minutos e de uso único. Não compartilhe este código.\n"
              + "Se você não pediu este código, ignore esta mensagem.";
      String html =
          "<p>Seu código para aprovar ou recusar reembolsos é <strong>"
              + code
              + "</strong>.</p><p>Válido por "
              + minutes
              + " minutos e de uso único. Não compartilhe este código.</p>";
      EmailDeliveryResult result =
          gateway.deliver(
              new EmailDeliveryRequest(
                  recipient,
                  "Código de acesso à aprovação de reembolso",
                  text,
                  html,
                  new MimeHeaders(null, null, null, "approval-login")));
      if (!EmailDeliverySettings.PROVIDER_CLOUDFLARE.equals(result.provider()) || result.fallback()) {
        throw new IllegalStateException(
            "código não confirmado pelo Cloudflare (provider="
                + result.provider()
                + ", fallback="
                + result.fallbackReason()
                + ")");
      }
    }
  }
}
