package com.acme.lab.inbox.producer.cloudflare;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.acme.lab.inbox.config.InboxPollConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class CloudflareAuthTokenProviderTest {

  @Test
  void prefersSpringPropertyOverOsEnv() throws Exception {
    var env = new MockEnvironment().withProperty("CLOUDFLARE_API_TOKEN", "from-spring-env");
    var provider = new CloudflareAuthTokenProvider(env, new ObjectMapper());
    var auth = new InboxPollConfig.Auth("CLOUDFLARE_API_TOKEN", null);
    CloudflareAuthTokenProvider.ResolvedToken resolved = provider.resolve(auth);
    assertEquals("from-spring-env", resolved.value());
    assertEquals(CloudflareAuthTokenProvider.ResolvedToken.Source.SPRING_ENV, resolved.source());
  }
}