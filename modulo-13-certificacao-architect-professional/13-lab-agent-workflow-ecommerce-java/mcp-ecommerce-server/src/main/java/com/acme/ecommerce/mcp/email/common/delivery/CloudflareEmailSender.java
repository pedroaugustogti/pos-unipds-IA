package com.acme.ecommerce.mcp.email.common.delivery;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.common.config.EmailSendSettings;
import com.acme.ecommerce.mcp.email.common.delivery.cloudflare.CloudflareSendApiResponse;
import com.acme.ecommerce.mcp.email.common.delivery.cloudflare.CloudflareSendRequest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

@Component
@LabSingletonBean
public class CloudflareEmailSender {

  private static final Duration TIMEOUT = Duration.ofSeconds(60);

  private final JsonMapper jsonMapper;
  private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

  public CloudflareEmailSender(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  public EmailDeliveryResult send(EmailSendSettings settings, EmailDeliveryRequest req)
      throws Exception {
    requireCredentials(settings);

    CloudflareSendRequest body =
        new CloudflareSendRequest(
            req.to(),
            CloudflareSendRequest.fromAddress(settings.from(), settings.fromName()),
            req.subject(),
            req.text(),
            StringUtils.hasText(req.html()) ? req.html() : null,
            settings.replyTo(),
            req.mimeHeaders().asDeliveryMap().isEmpty()
                ? null
                : req.mimeHeaders().asDeliveryMap());

    String base = settings.apiBaseUrl().replaceAll("/$", "");
    URI uri = URI.create(base + "/accounts/" + settings.accountId() + "/email/sending/send");
    String json = jsonMapper.writeValueAsString(body);

    HttpRequest httpReq =
        HttpRequest.newBuilder(uri)
            .timeout(TIMEOUT)
            .header("Authorization", "Bearer " + settings.cloudflareToken())
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();

    HttpResponse<String> res = httpClient.send(httpReq, HttpResponse.BodyHandlers.ofString());
    CloudflareSendApiResponse parsed = jsonMapper.readValue(res.body(), CloudflareSendApiResponse.class);

    if (res.statusCode() >= 400 || !parsed.success()) {
      String err =
          parsed.errors() != null && !parsed.errors().isEmpty()
              ? parsed.errors().getFirst().message()
              : "HTTP " + res.statusCode();
      throw new IllegalStateException(err);
    }

    CloudflareSendApiResponse.CloudflareSendResult result = parsed.result();
    List<String> delivered =
        result != null && result.delivered() != null ? result.delivered() : List.of();

    return new EmailDeliveryResult(
        EmailSendSettings.PROVIDER_CLOUDFLARE,
        result != null ? result.message_id() : null,
        null,
        false,
        null,
        delivered,
        result);
  }

  private static void requireCredentials(EmailSendSettings settings) {
    if (!StringUtils.hasText(settings.cloudflareToken())) {
      throw new IllegalStateException(
          "CLOUDFLARE_API_TOKEN ausente — configure em local/application-secrets.yml");
    }
    if (!StringUtils.hasText(settings.accountId())) {
      throw new IllegalStateException(
          "acme.mcp.cloudflare.account-id ausente");
    }
  }
}