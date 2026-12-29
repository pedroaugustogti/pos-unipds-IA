package com.acme.lab.email.delivery;

import java.nio.file.Path;

/** Remetente, provider (cloudflare | file), credenciais Cloudflare e outbox de fallback. */
public record EmailDeliverySettings(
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