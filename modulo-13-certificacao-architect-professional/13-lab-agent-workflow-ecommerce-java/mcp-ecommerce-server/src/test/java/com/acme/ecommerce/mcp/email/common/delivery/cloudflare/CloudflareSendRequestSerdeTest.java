package com.acme.ecommerce.mcp.email.common.delivery.cloudflare;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class CloudflareSendRequestSerdeTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  @Test
  void omitsNullFieldsForCloudflareSchema() throws Exception {
    CloudflareSendRequest body =
        new CloudflareSendRequest(
            "a@b.com",
            CloudflareSendRequest.fromAddress("from@b.com", "From"),
            "subj",
            "text",
            "<p>hi</p>",
            (String) null,
            (Map<String, String>) null);
    String json = jsonMapper.writeValueAsString(body);
    assertFalse(json.contains("null"));
    assertFalse(json.contains("reply_to"));
    assertFalse(json.contains("headers"));
    assertTrue(json.contains("\"from\":{\"address\":\"from@b.com\""));
  }
}