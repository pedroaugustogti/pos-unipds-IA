package com.acme.ecommerce.mcp.email.common.config;

import java.nio.file.Path;

/** Resolução de {@code acme.mcp.email-send} + Cloudflare + token. */
public record EmailSendSettings(
    String provider,
    String from,
    String fromName,
    String replyTo,
    String accountId,
    String apiBaseUrl,
    String cloudflareToken,
    boolean fallbackToFile,
    Path outboxDir) {

  public static final String PROVIDER_FILE = "file";
  public static final String PROVIDER_CLOUDFLARE = "cloudflare";

  public boolean isCloudflare() {
    return PROVIDER_CLOUDFLARE.equals(provider);
  }

  public boolean isFileOnly() {
    return PROVIDER_FILE.equals(provider);
  }
}