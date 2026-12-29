package com.acme.lab.email.delivery;

import java.nio.file.Path;

/**
 * Conexão de envio compartilhada (singleton por JVM): Cloudflare Email Sending com fallback para
 * arquivo {@code .eml} na outbox. Não conhece template nem regra de negócio; quem chama monta
 * assunto/corpo. Cada serviço fornece o próprio remetente e credenciais via {@link
 * EmailDeliverySettingsProvider}.
 */
public class EmailDeliveryGateway {

  static final String DEFAULT_OUTBOX_DIR_NAME = "lab-email-outbox";

  private final EmailDeliverySettingsProvider settingsProvider;
  private final CloudflareEmailSender cloudflareSender;
  private final FileEmailSender fileSender;

  public EmailDeliveryGateway(
      EmailDeliverySettingsProvider settingsProvider,
      CloudflareEmailSender cloudflareSender,
      FileEmailSender fileSender) {
    this.settingsProvider = settingsProvider;
    this.cloudflareSender = cloudflareSender;
    this.fileSender = fileSender;
  }

  /** Configuração atual (remetente, provider), para quem precisa validar antes de enviar. */
  public EmailDeliverySettings settings() {
    return settingsProvider.load();
  }

  public EmailDeliveryResult deliver(EmailDeliveryRequest request) throws Exception {
    EmailDeliverySettings settings = settingsProvider.load();
    Path outbox = resolveOutbox(settings);
    if (settings.isFileOnly()) {
      return sendFile(settings, request, outbox, null);
    }
    try {
      return cloudflareSender.send(settings, request);
    } catch (Exception e) {
      if (!settings.fallbackToFile()) {
        throw e;
      }
      return sendFile(settings, request, outbox, e.getMessage());
    }
  }

  private EmailDeliveryResult sendFile(
      EmailDeliverySettings settings,
      EmailDeliveryRequest request,
      Path outbox,
      String fallbackReason)
      throws Exception {
    FileEmailSender.Delivery d =
        fileSender.send(
            outbox,
            settings.from(),
            request.to(),
            request.subject(),
            request.text(),
            request.mimeHeaders().asDeliveryMap());
    return EmailDeliveryResult.fromFile(d, fallbackReason);
  }

  private static Path resolveOutbox(EmailDeliverySettings settings) {
    if (settings.outboxDir() != null) {
      return settings.outboxDir();
    }
    return Path.of(System.getProperty("java.io.tmpdir"), DEFAULT_OUTBOX_DIR_NAME);
  }
}
