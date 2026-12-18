package com.acme.lab.inbox.obs;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "acme.obs")
public record ObsProperties(
    boolean enabled,
    String jdbcUrl,
    String username,
    String password,
    String serviceName) {

  public String service() {
    return serviceName != null && !serviceName.isBlank() ? serviceName : "inbox-consumer";
  }
}