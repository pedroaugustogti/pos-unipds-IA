package com.acme.lab.email.delivery;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuração única de envio ({@code acme.email-delivery}), usada pelo MCP e pelo inbox-consumer.
 * Defaults em {@code acme-email-delivery-defaults.yml}; o token vem de {@code CLOUDFLARE_API_TOKEN}
 * (env ou {@code local/application-secrets.yml}), nunca do repositório.
 */
@ConfigurationProperties("acme.email-delivery")
public record EmailDeliveryProperties(
    @DefaultValue("cloudflare") String provider,
    String from,
    String fromName,
    String replyTo,
    @DefaultValue("true") boolean fallbackToFile,
    String outboxDir,
    Cloudflare cloudflare) {

  /** {@code apiToken}: segredo, não logar. */
  public record Cloudflare(String accountId, String apiBaseUrl, String apiToken) {}

  EmailDeliverySettings toSettings() {
    return new EmailDeliverySettings(
        normalizeProvider(provider),
        from,
        fromName,
        replyTo,
        cloudflare != null ? cloudflare.accountId() : null,
        cloudflare != null ? cloudflare.apiBaseUrl() : null,
        cloudflare != null ? cloudflare.apiToken() : null,
        fallbackToFile,
        outboxDir == null || outboxDir.isBlank() ? null : Path.of(outboxDir).normalize());
  }

  /** {@code wrangler} (legado) e vazio = cloudflare. */
  static String normalizeProvider(String configured) {
    if (configured == null || configured.isBlank() || "wrangler".equalsIgnoreCase(configured)) {
      return EmailDeliverySettings.PROVIDER_CLOUDFLARE;
    }
    if (EmailDeliverySettings.PROVIDER_FILE.equals(configured)
        || EmailDeliverySettings.PROVIDER_CLOUDFLARE.equals(configured)) {
      return configured;
    }
    throw new IllegalStateException("acme.email-delivery.provider inválido: " + configured);
  }
}
