package com.acme.ecommerce.mcp.email.common.delivery;

import java.util.LinkedHashMap;
import java.util.Map;

/** Headers MIME opcionais para reply / correlação lab. */
public record MimeHeaders(
    String inReplyTo, String references, String xLabEmailId, String xLabEmailTemplate) {

  public static MimeHeaders empty() {
    return new MimeHeaders(null, null, null, null);
  }

  public Map<String, String> asDeliveryMap() {
    Map<String, String> map = new LinkedHashMap<>();
    put(map, "In-Reply-To", inReplyTo);
    put(map, "References", references);
    put(map, "X-Lab-Email-Id", xLabEmailId);
    put(map, "X-Lab-Email-Template", xLabEmailTemplate);
    return Map.copyOf(map);
  }

  private static void put(Map<String, String> map, String key, String value) {
    if (value != null && !value.isBlank()) {
      map.put(key, value);
    }
  }
}