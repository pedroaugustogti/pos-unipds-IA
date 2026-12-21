package com.acme.ecommerce.mcp.email.application;

import com.acme.ecommerce.mcp.email.support.EmailSendConstants;
import java.util.LinkedHashMap;
import java.util.Map;

/** Resultado tipado do envio; {@link #toMap()} mantém contrato JSON do MCP. */
public sealed interface SendEmailResult permits SendEmailResult.Success, SendEmailResult.Failure {

  boolean ok();

  Map<String, Object> toMap();

  record Success(Map<String, Object> payload) implements SendEmailResult {

    @Override
    public boolean ok() {
      return true;
    }

    @Override
    public Map<String, Object> toMap() {
      return payload;
    }
  }

  record Failure(String message) implements SendEmailResult {

    @Override
    public boolean ok() {
      return false;
    }

    @Override
    public Map<String, Object> toMap() {
      return Map.of(EmailSendConstants.JSON_OK, false, EmailSendConstants.JSON_ERROR, message);
    }
  }

  static Failure failure(String message) {
    return new Failure(message);
  }

  static Success success(LinkedHashMap<String, Object> payload) {
    payload.put(EmailSendConstants.JSON_OK, true);
    return new Success(payload);
  }
}