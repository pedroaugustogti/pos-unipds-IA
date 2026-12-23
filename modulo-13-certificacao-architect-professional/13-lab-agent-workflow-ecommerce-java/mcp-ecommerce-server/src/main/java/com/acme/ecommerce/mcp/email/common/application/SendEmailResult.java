package com.acme.ecommerce.mcp.email.common.application;

import com.acme.ecommerce.mcp.email.common.EmailSendConstants;
import java.util.Map;

public sealed interface SendEmailResult permits SendEmailResult.Success, SendEmailResult.Failure {

  boolean ok();

  Map<String, Object> toMap();

  record Success(SendEmailPayload payload) implements SendEmailResult {

    @Override
    public boolean ok() {
      return true;
    }

    @Override
    public Map<String, Object> toMap() {
      return payload.toMcpMap();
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

  static Success success(SendEmailPayload payload) {
    return new Success(payload);
  }
}