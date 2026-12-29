package com.acme.lab.email.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class EmailDeliveryPropertiesTest {

  @Test
  void mapsToSettingsWithCloudflareCredentials() {
    var props =
        new EmailDeliveryProperties(
            "cloudflare",
            "suporte@x.com",
            "Suporte",
            null,
            true,
            " ",
            new EmailDeliveryProperties.Cloudflare("acc", "https://api", "tok"));

    EmailDeliverySettings s = props.toSettings();

    assertThat(s.isCloudflare()).isTrue();
    assertThat(s.accountId()).isEqualTo("acc");
    assertThat(s.cloudflareToken()).isEqualTo("tok");
    assertThat(s.outboxDir()).isNull();
  }

  @Test
  void legacyAndBlankProviderMeanCloudflare() {
    assertThat(EmailDeliveryProperties.normalizeProvider("wrangler")).isEqualTo("cloudflare");
    assertThat(EmailDeliveryProperties.normalizeProvider("")).isEqualTo("cloudflare");
    assertThat(EmailDeliveryProperties.normalizeProvider("file")).isEqualTo("file");
    assertThatThrownBy(() -> EmailDeliveryProperties.normalizeProvider("smtp"))
        .isInstanceOf(IllegalStateException.class);
  }
}
