package com.acme.ecommerce.mcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "acme.mcp")
public record AcmeMcpProperties(
    long autoMaxCents,
    int deliverySlaDays,
    String emailFrom,
    @DefaultValue("classpath:/templates/email/") String emailTemplatesLocation,
    InboxJdbc inbox) {

  public record InboxJdbc(String url, String username, String password) {}
}