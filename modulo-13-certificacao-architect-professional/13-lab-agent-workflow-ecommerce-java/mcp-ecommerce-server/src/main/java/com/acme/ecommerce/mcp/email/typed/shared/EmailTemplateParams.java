package com.acme.ecommerce.mcp.email.typed.shared;

import java.util.Map;

/** DTO com os valores dos {{param}} de um template. */
public interface EmailTemplateParams {

  /** Placeholders {{param}} com escape HTML. */
  Map<String, String> placeholders();

  /** Placeholders {{{param}}} inseridos sem escape (blocos HTML já montados). */
  default Map<String, String> rawPlaceholders() {
    return Map.of();
  }
}
