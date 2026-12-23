package com.acme.ecommerce.mcp.email.common.delivery;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.common.config.EmailSendSettings;
import com.acme.ecommerce.mcp.email.common.config.EmailSendSettingsLoader;
import java.nio.file.Path;
import org.springframework.stereotype.Component;

@Component
@LabSingletonBean
public class EmailDeliveryGateway {

  private final EmailSendSettingsLoader settingsLoader;
  private final CloudflareEmailSender cloudflareSender;
  private final FileEmailSender fileSender;
  private final OutboxPathResolver outboxPathResolver;

  public EmailDeliveryGateway(
      EmailSendSettingsLoader settingsLoader,
      CloudflareEmailSender cloudflareSender,
      FileEmailSender fileSender,
      OutboxPathResolver outboxPathResolver) {
    this.settingsLoader = settingsLoader;
    this.cloudflareSender = cloudflareSender;
    this.fileSender = fileSender;
    this.outboxPathResolver = outboxPathResolver;
  }

  public EmailDeliveryResult deliver(EmailDeliveryRequest request) throws Exception {
    EmailSendSettings settings = settingsLoader.load();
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
      EmailSendSettings settings,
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
    EmailDeliveryResult base = EmailDeliveryResult.fromFile(d, fallbackReason);
    if (fallbackReason == null) {
      return base;
    }
    return new EmailDeliveryResult(
        base.provider(),
        base.messageId(),
        base.path(),
        true,
        fallbackReason,
        base.delivered(),
        base.cloudflareResult());
  }

  private Path resolveOutbox(EmailSendSettings settings) {
    if (settings.outboxDir() != null) {
      return settings.outboxDir();
    }
    return outboxPathResolver.resolve();
  }
}