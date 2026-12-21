package com.acme.lab.inbox.producer.cloudflare;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Paridade {@code kv-inbox-source.mjs} {@code resolveToken}; lê também o {@code .env} do Spring. */
@Component
public class CloudflareAuthTokenProvider {

  private static final Logger log = LoggerFactory.getLogger(CloudflareAuthTokenProvider.class);

  private final Environment environment;
  private final ObjectMapper objectMapper;

  public CloudflareAuthTokenProvider(Environment environment, ObjectMapper objectMapper) {
    this.environment = environment;
    this.objectMapper = objectMapper;
  }

  public record ResolvedToken(String value, Source source, String detail) {
    enum Source {
      SPRING_ENV,
      OS_ENV,
      MCP_REMOTE_CACHE
    }
  }

  public ResolvedToken resolve(InboxPollConfig.Auth auth) throws IOException {
    String envName =
        auth.envTokenVar() != null && !auth.envTokenVar().isBlank()
            ? auth.envTokenVar()
            : "CLOUDFLARE_API_TOKEN";
    String fromSpring = environment.getProperty(envName);
    if (fromSpring != null && !fromSpring.isBlank()) {
      return new ResolvedToken(fromSpring.strip(), ResolvedToken.Source.SPRING_ENV, envName);
    }
    String fromOs = System.getenv(envName);
    if (fromOs != null && !fromOs.isBlank()) {
      return new ResolvedToken(fromOs.strip(), ResolvedToken.Source.OS_ENV, envName);
    }
    String rel = auth.mcpRemoteTokenCache();
    if (rel == null || rel.isBlank()) {
      throw new IllegalStateException(
          "Defina "
              + envName
              + " (11-lab/.env ou Eclipse Environment). API Token do dashboard — OAuth MCP não vale no REST KV.");
    }
    Path tokFile = Path.of(System.getProperty("user.home")).resolve(rel).normalize();
    try {
      JsonNode j = objectMapper.readTree(Files.readString(tokFile));
      JsonNode token = j.get("access_token");
      if (token != null && token.isTextual() && !token.asText().isBlank()) {
        log.warn(
            "cf_kv_token_source=mcp_remote_cache ({} ausente). Se CF 401, use API Token em .env",
            envName);
        return new ResolvedToken(
            token.asText().strip(), ResolvedToken.Source.MCP_REMOTE_CACHE, tokFile.toString());
      }
    } catch (IOException ignored) {
      // fallthrough
    }
    throw new IllegalStateException(
        "Defina "
            + envName
            + " ou atualize cache mcp-remote em ~/"
            + rel
            + " — REST KV exige API Token (Workers KV Storage Read).");
  }
}