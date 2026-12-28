package com.acme.ecommerce.mcp.support;

/** Falha de validação ou de negócio exposta como erro de tool MCP. */
public class ToolFailure extends RuntimeException {

  public ToolFailure(String message) {
    super(message);
  }
}
