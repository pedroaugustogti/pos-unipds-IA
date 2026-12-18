package com.acme.ecommerce.mcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "acme.mcp")
public record AcmeMcpProperties(
    long autoMaxCents,
    int deliverySlaDays,
    String nodeLabRoot,
    String emailFrom,
    String emailOutboxDir,
    InboxJdbc inbox) {

  public record InboxJdbc(String jdbcUrl, String username, String password) {}
}