package com.acme.ecommerce.mcp.refund.stripe;

import com.acme.ecommerce.mcp.support.ToolFailure;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reembolso real no Stripe ({@code POST /v1/refunds}) contra o payment intent capturado do pedido.
 *
 * <p>A chave vem de {@code acme.stripe.secret-key} (variável de ambiente {@code ACME_STRIPE_SECRET_KEY}); ela
 * nunca é escrita em log nem em erro. A chave de idempotência é a do próprio refund, então uma repetição não
 * gera segundo reembolso no Stripe.
 */
@Component
public class StripeRefundClient {

  private static final Duration TIMEOUT = Duration.ofSeconds(20);
  private static final Logger log = LoggerFactory.getLogger(StripeRefundClient.class);

  private final String secretKey;
  private final String baseUrl;
  private final HttpClient http;

  public StripeRefundClient(
      @Value("${acme.stripe.secret-key:${ACME_STRIPE_SECRET_KEY:}}") String secretKey,
      @Value("${acme.stripe.base-url:https://api.stripe.com}") String baseUrl) {
    this.secretKey = secretKey;
    this.baseUrl = stripTrailingSlash(baseUrl);
    this.http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    log.info("stripe refund key {}", secretKey == null || secretKey.isBlank() ? "ausente" : "configurada");
  }

  /** Resultado do refund no Stripe: id do refund ({@code re_...}) e status ({@code succeeded} ou {@code pending}). */
  public record Refund(String id, String status) {}

  public Refund refund(String paymentIntentId, long amountCents, String idempotencyKey) {
    if (secretKey == null || secretKey.isBlank()) {
      throw new ToolFailure("Refund Stripe bloqueado: chave ausente (defina ACME_STRIPE_SECRET_KEY)");
    }
    String form =
        "payment_intent=" + encode(paymentIntentId) + "&amount=" + amountCents;
    HttpRequest request =
        HttpRequest.newBuilder(URI.create(baseUrl + "/v1/refunds"))
            .timeout(TIMEOUT)
            .header("Authorization", "Bearer " + secretKey)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .header("Idempotency-Key", idempotencyKey)
            .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
            .build();
    HttpResponse<String> response;
    try {
      response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new ToolFailure("Refund Stripe não concluído: falha de rede (" + e.getClass().getSimpleName() + ")");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new ToolFailure("Refund Stripe interrompido");
    }
    if (response.statusCode() / 100 != 2) {
      throw new ToolFailure("Refund Stripe recusado (HTTP " + response.statusCode() + ")");
    }
    JsonNode body = JsonMapper.builder().build().readTree(response.body());
    String id = body.path("id").asString("");
    String status = body.path("status").asString("");
    if (id.isBlank() || !(status.equals("succeeded") || status.equals("pending"))) {
      throw new ToolFailure("Refund Stripe com resposta inesperada (status=" + status + ")");
    }
    return new Refund(id, status);
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  private static String stripTrailingSlash(String url) {
    return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
  }
}
