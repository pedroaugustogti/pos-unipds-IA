package com.acme.ecommerce.mcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "acme.mcp")
public record AcmeMcpProperties(
    long autoMaxCents,
    int deliverySlaDays,
    String emailFrom,
    String emailOutboxDir,
    /** {@code local/application-secrets.yml} — não logar. */
    String cloudflareApiToken,
    @DefaultValue("classpath:/templates/email/") String emailTemplatesLocation,
    EmailSend emailSend,
    Cloudflare cloudflare,
    InboxJdbc inbox) {

  public record EmailSend(
      @DefaultValue("cloudflare") String provider,
      String from,
      String fromName,
      String replyTo,
      @DefaultValue("true") boolean fallbackToFile) {}

  public record Cloudflare(String accountId, String apiBaseUrl) {}

  public record InboxJdbc(String url, String username, String password) {}
}