package com.acme.ecommerce.mcp.email.delivery;

public record EmailDeliveryRequest(
    String to, String subject, String text, String html, MimeHeaders mimeHeaders) {}