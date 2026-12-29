package com.acme.lab.inbox.consumer.config;

import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class McpClientStartupLogger {

  private static final String HTTP_URL =
      "spring.ai.mcp.client.streamable-http.connections.ecommerce.url";
  private static final String HTTP_ENDPOINT =
      "spring.ai.mcp.client.streamable-http.connections.ecommerce.endpoint";

  private static final Logger log = LoggerFactory.getLogger(McpClientStartupLogger.class);

  private final Environment environment;
  private final Optional<SyncMcpToolCallbackProvider> mcpTools;

  public McpClientStartupLogger(
      Environment environment, Optional<SyncMcpToolCallbackProvider> mcpTools) {
    this.environment = environment;
    this.mcpTools = mcpTools;
  }

  @EventListener(ApplicationReadyEvent.class)
  void logMcpMode() {
    String base =
        environment.getProperty(HTTP_URL, environment.getProperty("ACME_MCP_HTTP_URL", "http://localhost:8090"));
    String endpoint =
        environment.getProperty(HTTP_ENDPOINT, environment.getProperty("ACME_MCP_HTTP_ENDPOINT", "/acme-mcp"));
    ToolCallback[] callbacks =
        mcpTools.map(SyncMcpToolCallbackProvider::getToolCallbacks).orElseGet(() -> new ToolCallback[0]);
    String sample =
        Arrays.stream(callbacks)
            .limit(4)
            .map(cb -> cb.getToolDefinition().name())
            .collect(Collectors.joining(", "));
    log.info(
        "mcp_client mode=remote url={}{} tools={} sample=[{}] (esperado: acme-ecommerce / lookup_order, send_email, …)",
        base,
        endpoint,
        callbacks.length,
        sample.isEmpty() ? "—" : sample);
    if (callbacks.length == 0) {
      log.warn("mcp_client tools=0; suba EcommerceMcpApplication (profile http) antes do consumer");
    }
  }
}