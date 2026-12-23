package com.acme.ecommerce.mcp.email.common.delivery;

import com.acme.ecommerce.mcp.email.common.delivery.cloudflare.CloudflareSendApiResponse.CloudflareSendResult;
import java.util.List;

public record EmailDeliveryResult(
    String provider,
    String messageId,
    String path,
    boolean fallback,
    String fallbackReason,
    List<String> delivered,
    CloudflareSendResult cloudflareResult) {

  static EmailDeliveryResult fromFile(FileEmailSender.Delivery d, String fallbackReason) {
    return new EmailDeliveryResult(
        d.provider(),
        d.messageId(),
        d.path(),
        fallbackReason != null,
        fallbackReason,
        List.of(),
        null);
  }
}