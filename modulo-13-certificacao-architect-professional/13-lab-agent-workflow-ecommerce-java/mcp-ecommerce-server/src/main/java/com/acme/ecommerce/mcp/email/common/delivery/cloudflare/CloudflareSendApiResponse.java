package com.acme.ecommerce.mcp.email.common.delivery.cloudflare;

import java.util.List;

public record CloudflareSendApiResponse(
    boolean success, List<CloudflareApiError> errors, CloudflareSendResult result) {

  public record CloudflareApiError(String message, Integer code) {}

  public record CloudflareSendResult(
      String message_id, List<String> delivered, List<String> queued) {}
}