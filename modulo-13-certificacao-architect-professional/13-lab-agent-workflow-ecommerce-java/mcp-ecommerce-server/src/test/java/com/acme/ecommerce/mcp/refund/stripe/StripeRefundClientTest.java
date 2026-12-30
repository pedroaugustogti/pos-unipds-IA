package com.acme.ecommerce.mcp.refund.stripe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.acme.ecommerce.mcp.support.ToolFailure;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Stub local da API do Stripe: confere a requisição de refund sem falar com o Stripe de verdade. */
class StripeRefundClientTest {

  private HttpServer server;
  private final AtomicReference<String> lastPath = new AtomicReference<>();
  private final AtomicReference<String> lastAuth = new AtomicReference<>();
  private final AtomicReference<String> lastIdempotency = new AtomicReference<>();
  private final AtomicReference<String> lastBody = new AtomicReference<>();
  private volatile int responseCode = 200;
  private volatile String responseBody = "{\"id\":\"re_123\",\"status\":\"succeeded\"}";

  @BeforeEach
  void start() throws IOException {
    server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          lastPath.set(exchange.getRequestURI().getPath());
          lastAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
          lastIdempotency.set(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
          lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(responseCode, bytes.length);
          try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
          }
        });
    server.start();
  }

  @AfterEach
  void stop() {
    server.stop(0);
  }

  private String baseUrl() {
    return "http://localhost:" + server.getAddress().getPort();
  }

  @Test
  void postsRefundWithPaymentIntentAmountAndIdempotencyKey() {
    StripeRefundClient client = new StripeRefundClient("sk_test_dummy", baseUrl());

    StripeRefundClient.Refund refund = client.refund("pi_abc", 12490L, "lab-refund:10008:x:12490");

    assertThat(refund.id()).isEqualTo("re_123");
    assertThat(refund.status()).isEqualTo("succeeded");
    assertThat(lastPath.get()).isEqualTo("/v1/refunds");
    assertThat(lastAuth.get()).isEqualTo("Bearer sk_test_dummy");
    assertThat(lastIdempotency.get()).isEqualTo("lab-refund:10008:x:12490");
    assertThat(lastBody.get()).isEqualTo("payment_intent=pi_abc&amount=12490");
  }

  @Test
  void stripeErrorIsFailClosedWithoutLeakingKey() {
    responseCode = 402;
    responseBody = "{\"error\":{\"message\":\"card declined\"}}";
    StripeRefundClient client = new StripeRefundClient("sk_test_dummy", baseUrl());

    assertThatThrownBy(() -> client.refund("pi_abc", 100L, "k"))
        .isInstanceOf(ToolFailure.class)
        .hasMessageContaining("HTTP 402")
        .satisfies(e -> assertThat(e.getMessage()).doesNotContain("sk_test_dummy"));
  }

  @Test
  void unexpectedStatusIsRejected() {
    responseBody = "{\"id\":\"re_9\",\"status\":\"failed\"}";
    StripeRefundClient client = new StripeRefundClient("sk_test_dummy", baseUrl());

    assertThatThrownBy(() -> client.refund("pi_abc", 100L, "k"))
        .isInstanceOf(ToolFailure.class)
        .hasMessageContaining("resposta inesperada");
  }

  @Test
  void missingKeyFailsBeforeAnyRequest() {
    StripeRefundClient client = new StripeRefundClient("", baseUrl());

    assertThatThrownBy(() -> client.refund("pi_abc", 100L, "k"))
        .isInstanceOf(ToolFailure.class)
        .hasMessageContaining("ACME_STRIPE_SECRET_KEY");
    assertThat(lastPath.get()).isNull();
  }
}
