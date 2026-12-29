package com.acme.lab.email.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EmailDeliveryGatewayTest {

  @TempDir Path outbox;

  private final CloudflareEmailSender cloudflare = mock(CloudflareEmailSender.class);
  private final EmailDeliveryRequest request =
      new EmailDeliveryRequest("a@b.com", "Assunto", "corpo", null, MimeHeaders.empty());

  private EmailDeliverySettings settings(String provider, boolean fallback) {
    return new EmailDeliverySettings(
        provider, "from@x.com", "From", null, "acc", "https://api", "tok", fallback, outbox);
  }

  @Test
  void fileProviderWritesEmlAndNeverCallsCloudflare() throws Exception {
    var gateway = new EmailDeliveryGateway(() -> settings("file", true), cloudflare, new FileEmailSender());

    EmailDeliveryResult result = gateway.deliver(request);

    assertThat(result.provider()).isEqualTo("file");
    assertThat(result.fallback()).isFalse();
    assertThat(Files.exists(Path.of(result.path()))).isTrue();
    verify(cloudflare, never()).send(any(), any());
  }

  @Test
  void cloudflareFailureFallsBackToFileWithReason() throws Exception {
    when(cloudflare.send(any(), any())).thenThrow(new IllegalStateException("HTTP 401"));
    var gateway = new EmailDeliveryGateway(() -> settings("cloudflare", true), cloudflare, new FileEmailSender());

    EmailDeliveryResult result = gateway.deliver(request);

    assertThat(result.fallback()).isTrue();
    assertThat(result.fallbackReason()).isEqualTo("HTTP 401");
  }

  @Test
  void cloudflareFailureWithoutFallbackPropagates() throws Exception {
    when(cloudflare.send(any(), any())).thenThrow(new IllegalStateException("HTTP 401"));
    var gateway = new EmailDeliveryGateway(() -> settings("cloudflare", false), cloudflare, new FileEmailSender());

    assertThatThrownBy(() -> gateway.deliver(request)).hasMessage("HTTP 401");
  }
}
