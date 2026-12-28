package com.acme.ecommerce.mcp.email.common.delivery.cloudflare;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CloudflareSendRequest(
    String to,
    Object from,
    String subject,
    String text,
    String html,
    String reply_to,
    Map<String, String> headers) {

  public record FromWithName(String address, String name) {}

  public static Object fromAddress(String address, String displayName) {
    if (displayName != null && !displayName.isBlank()) {
      return new FromWithName(address, displayName);
    }
    return address;
  }
}