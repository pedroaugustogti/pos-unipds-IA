package com.acme.ecommerce.mcp.email.support.shared.format;

import com.acme.ecommerce.mcp.email.support.shared.SupportEnrichmentCopy;

/** Nome curto para saudação do cliente. */
public final class TemplateVarsMutator {

  private TemplateVarsMutator() {}

  public static String firstName(String fullName) {
    if (fullName == null || fullName.isBlank()) {
      return SupportEnrichmentCopy.DEFAULT_CUSTOMER_NAME;
    }
    String trimmed = fullName.trim();
    int space = trimmed.indexOf(' ');
    return space > 0 ? trimmed.substring(0, space) : trimmed;
  }
}
