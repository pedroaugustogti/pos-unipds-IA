package com.acme.lab.inbox.producer.cloudflare;

import com.acme.lab.inbox.config.InboxPollConfig;
import com.acme.lab.inbox.config.InboxProperties;
import com.acme.lab.inbox.producer.http.LabHttpClientFactory;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Primeiro contato HTTP com a caixa {@code suporte@} no lab: API KV Cloudflare (Worker grava
 * {@code pending} / {@code meta:*} / {@code raw:*}). Não há IMAP — ver {@link #getValue(String)}.
 */
@Component
@ConditionalOnProperty(
    prefix = "acme.inbox",
    name = "mailbox-source",
    havingValue = "cloudflare-kv",
    matchIfMissing = true)
public class CloudflareKvClient {

  private static final Logger log = LoggerFactory.getLogger(CloudflareKvClient.class);

  private final InboxProperties inboxProperties;
  private final ObjectMapper objectMapper;
  private final CloudflareAuthTokenProvider authTokenProvider;
  private final AtomicBoolean firstContactLogged = new AtomicBoolean();
  private final HttpClient http;

  public CloudflareKvClient(
      InboxProperties inboxProperties,
      ObjectMapper objectMapper,
      CloudflareAuthTokenProvider authTokenProvider,
      LabHttpClientFactory httpClientFactory) {
    this.inboxProperties = inboxProperties;
    this.objectMapper = objectMapper;
    this.authTokenProvider = authTokenProvider;
    this.http = httpClientFactory.create(Duration.ofSeconds(30));
  }

  /**
   * IDs ainda não consumidos pelo pipeline: fila {@code pending} ∪ {@code meta:*} com {@code synced ≠ true}.
   */
  public List<String> listMailboxKvIds() throws IOException {
    Set<String> ids = new LinkedHashSet<>(listPendingKvIds());
    ids.addAll(listUnsyncedMetaKvIds());
    return List.copyOf(ids);
  }

  /** Marca {@code meta.synced=true} e remove o id da fila {@code pending} (best-effort). */
  public void ackConsumed(String kvId) throws IOException {
    markMetaSynced(kvId);
    removeFromPending(kvId);
  }

  public List<String> listPendingKvIds() throws IOException {
    InboxPollConfig cfg = inboxProperties.requirePoll();
    InboxPollConfig.KvKeys keys = cfg.kvKeysOrDefault();
    String pendingKey = keys.pending() != null ? keys.pending() : "pending";
    try {
      String raw = getValue(pendingKey);
      if (raw == null || raw.isBlank()) {
        return List.of();
      }
      List<String> pending = objectMapper.readValue(raw, new TypeReference<>() {});
      return pending != null ? pending : List.of();
    } catch (CloudflareKvNotFoundException e) {
      return List.of();
    }
  }

  private List<String> listUnsyncedMetaKvIds() throws IOException {
    InboxPollConfig cfg = inboxProperties.requirePoll();
    InboxPollConfig.KvKeys keys = cfg.kvKeysOrDefault();
    String metaPrefix = keys.metaPrefix() != null ? keys.metaPrefix() : "meta:";
    List<String> metaIds = listKvIdsWithPrefix(metaPrefix);
    List<String> unsynced = new ArrayList<>();
    for (String kvId : metaIds) {
      try {
        if (!isMetaSynced(kvId)) {
          unsynced.add(kvId);
        }
      } catch (CloudflareKvNotFoundException e) {
        log.debug("kv_meta_missing kvId={}", kvId);
      }
    }
    return unsynced;
  }

  private List<String> listKvIdsWithPrefix(String keyPrefix) throws IOException {
    InboxPollConfig cfg = inboxProperties.requirePoll();
    String accountId = cfg.cloudflare().accountId();
    String ns = cfg.cloudflare().kvNamespaceId();
    List<String> out = new ArrayList<>();
    String cursor = null;
    do {
      StringBuilder path =
          new StringBuilder("/accounts/")
              .append(accountId)
              .append("/storage/kv/namespaces/")
              .append(ns)
              .append("/keys?prefix=")
              .append(URLEncoder.encode(keyPrefix, StandardCharsets.UTF_8))
              .append("&limit=1000");
      if (cursor != null) {
        path.append("&cursor=").append(URLEncoder.encode(cursor, StandardCharsets.UTF_8));
      }
      JsonNode root = apiGetJson(path.toString());
      for (JsonNode item : root.path("result")) {
        String name = item.path("name").asText(null);
        if (name != null && name.startsWith(keyPrefix)) {
          String id = name.substring(keyPrefix.length());
          if (!id.isBlank()) {
            out.add(id);
          }
        }
      }
      JsonNode info = root.path("result_info");
      String next = info.path("cursor").asText(null);
      cursor = next != null && !next.isBlank() ? next : null;
    } while (cursor != null);
    return out;
  }

  private boolean isMetaSynced(String kvId) throws IOException {
    KvMeta meta = readMeta(kvId);
    return Boolean.TRUE.equals(meta.synced());
  }

  private KvMeta readMeta(String kvId) throws IOException {
    InboxPollConfig cfg = inboxProperties.requirePoll();
    InboxPollConfig.KvKeys keys = cfg.kvKeysOrDefault();
    String metaPrefix = keys.metaPrefix() != null ? keys.metaPrefix() : "meta:";
    String metaRaw = getValue(metaPrefix + kvId);
    return objectMapper.readValue(metaRaw, KvMeta.class);
  }

  private void markMetaSynced(String kvId) throws IOException {
    InboxPollConfig cfg = inboxProperties.requirePoll();
    InboxPollConfig.KvKeys keys = cfg.kvKeysOrDefault();
    String metaPrefix = keys.metaPrefix() != null ? keys.metaPrefix() : "meta:";
    String key = metaPrefix + kvId;
    String metaRaw = getValue(key);
    JsonNode tree = objectMapper.readTree(metaRaw);
    if (tree instanceof ObjectNode obj) {
      obj.put("synced", true);
      putValue(key, objectMapper.writeValueAsString(obj));
    }
  }

  private void removeFromPending(String kvId) throws IOException {
    InboxPollConfig cfg = inboxProperties.requirePoll();
    InboxPollConfig.KvKeys keys = cfg.kvKeysOrDefault();
    String pendingKey = keys.pending() != null ? keys.pending() : "pending";
    List<String> pending;
    try {
      String raw = getValue(pendingKey);
      pending =
          objectMapper.readValue(
              raw != null && !raw.isBlank() ? raw : "[]", new TypeReference<>() {});
    } catch (CloudflareKvNotFoundException e) {
      return;
    }
    if (pending == null || !pending.remove(kvId)) {
      return;
    }
    putValue(pendingKey, objectMapper.writeValueAsString(pending));
  }

  public InboxKvMessage fetchMessage(String kvId) throws IOException {
    InboxPollConfig cfg = inboxProperties.requirePoll();
    InboxPollConfig.KvKeys keys = cfg.kvKeysOrDefault();
    String metaPrefix = keys.metaPrefix() != null ? keys.metaPrefix() : "meta:";
    String rawPrefix = keys.rawPrefix() != null ? keys.rawPrefix() : "raw:";

    KvMeta meta = readMeta(kvId);
    String b64 = getValue(rawPrefix + kvId);
    byte[] raw = java.util.Base64.getDecoder().decode(b64.strip());
    return new InboxKvMessage(
        kvId,
        meta.subject() != null ? meta.subject() : "",
        meta.to() != null ? meta.to() : "",
        raw);
  }

  private JsonNode apiGetJson(String path) throws IOException {
    InboxPollConfig cfg = inboxProperties.requirePoll();
    CloudflareAuthTokenProvider.ResolvedToken resolved =
        authTokenProvider.resolve(cfg.authOrDefault());
    URI uri = URI.create(cfg.apiBaseOrDefault() + path);
    HttpRequest request =
        HttpRequest.newBuilder(uri)
            .timeout(Duration.ofSeconds(60))
            .header("Authorization", "Bearer " + resolved.value())
            .GET()
            .build();
    HttpResponse<String> response = send(request);
    if (response.statusCode() < 200 || response.statusCode() >= 300) {
      throw new IOException("CF " + response.statusCode() + " " + path);
    }
    return objectMapper.readTree(response.body());
  }

  private void putValue(String key, String body) throws IOException {
    InboxPollConfig cfg = inboxProperties.requirePoll();
    if (cfg.cloudflare() == null) {
      throw new IllegalStateException("inbox-poll.json: cloudflare.* ausente");
    }
    String accountId = cfg.cloudflare().accountId();
    String ns = cfg.cloudflare().kvNamespaceId();
    String encodedKey = URLEncoder.encode(key, StandardCharsets.UTF_8);
    String path =
        "/accounts/"
            + accountId
            + "/storage/kv/namespaces/"
            + ns
            + "/values/"
            + encodedKey;
    CloudflareAuthTokenProvider.ResolvedToken resolved =
        authTokenProvider.resolve(cfg.authOrDefault());
    URI uri = URI.create(cfg.apiBaseOrDefault() + path);
    HttpRequest request =
        HttpRequest.newBuilder(uri)
            .timeout(Duration.ofSeconds(60))
            .header("Authorization", "Bearer " + resolved.value())
            .header("Content-Type", "text/plain")
            .PUT(HttpRequest.BodyPublishers.ofString(body != null ? body : ""))
            .build();
    HttpResponse<String> response = send(request);
    if (response.statusCode() < 200 || response.statusCode() >= 300) {
      String snippet = response.body() != null ? response.body() : "";
      if (snippet.length() > 300) {
        snippet = snippet.substring(0, 300);
      }
      throw new IOException("CF PUT " + response.statusCode() + " " + path + ": " + snippet);
    }
  }

  /** Primeiro GET Bearer → {@code .../kv/namespaces/{id}/values/{key}} (paridade cfGet em kv-inbox-source.mjs). */
  private String getValue(String key) throws IOException {
    InboxPollConfig cfg = inboxProperties.requirePoll();
    if (cfg.cloudflare() == null) {
      throw new IllegalStateException("inbox-poll.json: cloudflare.* ausente");
    }
    String accountId = cfg.cloudflare().accountId();
    String ns = cfg.cloudflare().kvNamespaceId();
    if (accountId == null || ns == null) {
      throw new IllegalStateException("inbox-poll.json: accountId/kvNamespaceId obrigatórios");
    }
    String encodedKey = URLEncoder.encode(key, StandardCharsets.UTF_8);
    String path =
        "/accounts/"
            + accountId
            + "/storage/kv/namespaces/"
            + ns
            + "/values/"
            + encodedKey;
    CloudflareAuthTokenProvider.ResolvedToken resolved =
        authTokenProvider.resolve(cfg.authOrDefault());
    String token = resolved.value();
    URI uri = URI.create(cfg.apiBaseOrDefault() + path);
    if (firstContactLogged.compareAndSet(false, true)) {
      String acceptTo =
          cfg.email() != null && cfg.email().acceptTo() != null ? cfg.email().acceptTo() : "?";
      log.info(
          "cf_kv_first_contact acceptTo={} kvNamespaceId={} uri={} firstKvKey={} tokenSource={} tokenRef={}",
          acceptTo,
          ns,
          uri,
          key,
          resolved.source(),
          resolved.detail());
    }
    HttpRequest request =
        HttpRequest.newBuilder(uri)
            .timeout(Duration.ofSeconds(60))
            .header("Authorization", "Bearer " + token)
            .GET()
            .build();
    HttpResponse<String> response = send(request);
    if (response.statusCode() == 404) {
      throw new CloudflareKvNotFoundException(key);
    }
    if (response.statusCode() < 200 || response.statusCode() >= 300) {
      String body = response.body() != null ? response.body() : "";
      String snippet = body.length() > 300 ? body.substring(0, 300) : body;
      if (snippet.contains("10009") || snippet.contains("10007")) {
        throw new CloudflareKvNotFoundException(key);
      }
      if (response.statusCode() == 401) {
        throw new IOException(
            "CF 401 "
                + path
                + ": "
                + snippet
                + " — use API Token (Dashboard → API Tokens) com Workers KV Storage Read em "
                + resolved.detail()
                + ". OAuth MCP (tokenSource=MCP_REMOTE_CACHE) não autentica REST KV.");
      }
      throw new IOException("CF " + response.statusCode() + " " + path + ": " + snippet);
    }
    return response.body();
  }

  private HttpResponse<String> send(HttpRequest request) throws IOException {
    try {
      return http.send(request, HttpResponse.BodyHandlers.ofString());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IOException("Cloudflare KV interrompido: " + request.uri(), e);
    }
  }

  @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
  public record KvMeta(String from, String to, String subject, String slug, Boolean synced) {}

  public record InboxKvMessage(String kvId, String subject, String to, byte[] raw) {}

  static final class CloudflareKvNotFoundException extends IOException {
    CloudflareKvNotFoundException(String key) {
      super("KV key not found: " + key);
    }
  }
}