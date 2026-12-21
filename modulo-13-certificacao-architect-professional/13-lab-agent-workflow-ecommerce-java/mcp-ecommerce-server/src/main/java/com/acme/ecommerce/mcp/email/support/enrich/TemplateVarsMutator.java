package com.acme.ecommerce.mcp.email.support.enrich;

import java.util.Map;

final class TemplateVarsMutator {

  private TemplateVarsMutator() {}

  static void putIfBlank(Map<String, Object> vars, String key, Object value) {
    if (SupportText.text(vars.get(key)) != null || value == null) {
      return;
    }
    String asText = value instanceof String s ? s : String.valueOf(value);
    if (!asText.isBlank()) {
      vars.put(key, asText);
    }
  }

  static String firstName(String fullName) {
    if (fullName == null || fullName.isBlank()) {
      return "Cliente";
    }
    String trimmed = fullName.trim();
    int space = trimmed.indexOf(' ');
    return space > 0 ? trimmed.substring(0, space) : trimmed;
  }
}