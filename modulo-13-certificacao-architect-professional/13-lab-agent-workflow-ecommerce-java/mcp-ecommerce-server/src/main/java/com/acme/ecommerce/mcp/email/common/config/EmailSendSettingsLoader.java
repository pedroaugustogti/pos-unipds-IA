package com.acme.ecommerce.mcp.email.common.config;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.config.LabSingletonBean;
import java.nio.file.Path;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@LabSingletonBean
public class EmailSendSettingsLoader {

  private static final String DEFAULT_CF_API = "https://api.cloudflare.com/client/v4";

  private final AcmeMcpProperties properties;

  public EmailSendSettingsLoader(AcmeMcpProperties properties) {
    this.properties = properties;
  }

  public EmailSendSettings load() {
    AcmeMcpProperties.EmailSend es = properties.emailSend();
    if (es == null) {
      throw new IllegalStateException("acme.mcp.email-send obrigatório (acme-mcp-defaults.yml)");
    }
    AcmeMcpProperties.Cloudflare cf = properties.cloudflare();
    String provider = normalizeProvider(es.provider());
    String from = coalesce(es.from(), properties.emailFrom());
    String accountId = cf != null ? cf.accountId() : null;
    String apiBaseUrl =
        cf != null && StringUtils.hasText(cf.apiBaseUrl()) ? cf.apiBaseUrl() : DEFAULT_CF_API;
    Path outboxDir =
        StringUtils.hasText(properties.emailOutboxDir())
            ? Path.of(properties.emailOutboxDir()).normalize()
            : null;

    return new EmailSendSettings(
        provider,
        from,
        es.fromName(),
        es.replyTo(),
        accountId,
        apiBaseUrl,
        properties.cloudflareApiToken(),
        es.fallbackToFile(),
        outboxDir);
  }

  private static String normalizeProvider(String configured) {
    if (!StringUtils.hasText(configured) || "wrangler".equalsIgnoreCase(configured)) {
      return EmailSendSettings.PROVIDER_CLOUDFLARE;
    }
    if (EmailSendSettings.PROVIDER_FILE.equals(configured)
        || EmailSendSettings.PROVIDER_CLOUDFLARE.equals(configured)) {
      return configured;
    }
    throw new IllegalStateException("acme.mcp.email-send.provider inválido: " + configured);
  }

  private static String coalesce(String primary, String fallback) {
    return StringUtils.hasText(primary) ? primary : fallback;
  }
}