package com.acme.ecommerce.mcp.email.common.delivery;

public record EmailDeliveryRequest(
    String to, String subject, String text, String html, MimeHeaders mimeHeaders) {}