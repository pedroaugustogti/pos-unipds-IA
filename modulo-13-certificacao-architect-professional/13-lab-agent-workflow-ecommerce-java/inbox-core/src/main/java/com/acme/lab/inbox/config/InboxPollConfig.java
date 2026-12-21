package com.acme.lab.inbox.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Cloudflare KV inbox poll (ex-{@code lab/config/inbox-poll.json}). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record InboxPollConfig(
    Cloudflare cloudflare, Email email, KvKeys kvKeys, Poll poll, Auth auth) {

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Cloudflare(
      String accountId, String kvNamespaceId, String apiBaseUrl, String zoneName) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Email(String acceptTo, String forwardTo) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record KvKeys(String pending, String metaPrefix, String rawPrefix) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Poll(Integer intervalSeconds) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Auth(String envTokenVar, String mcpRemoteTokenCache) {}

  public KvKeys kvKeysOrDefault() {
    return kvKeys != null ? kvKeys : new KvKeys("pending", "meta:", "raw:");
  }

  public Auth authOrDefault() {
    return auth != null ? auth : new Auth("CLOUDFLARE_API_TOKEN", null);
  }

  public String apiBaseOrDefault() {
    if (cloudflare == null || cloudflare.apiBaseUrl() == null || cloudflare.apiBaseUrl().isBlank()) {
      return "https://api.cloudflare.com/client/v4";
    }
    return cloudflare.apiBaseUrl();
  }
}