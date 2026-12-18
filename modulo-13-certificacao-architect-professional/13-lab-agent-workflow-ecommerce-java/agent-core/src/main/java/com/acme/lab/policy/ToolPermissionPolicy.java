package com.acme.lab.policy;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

@Component
public class ToolPermissionPolicy {

  private static final Logger log = LoggerFactory.getLogger(ToolPermissionPolicy.class);
  private static final String RESOURCE = "config/tool-permissions.yaml";

  private final Map<AgentRole, RoleRules> rulesByRole;

  public ToolPermissionPolicy() {
    this.rulesByRole = loadRules();
  }

  public boolean isAllowed(AgentRole role, String toolName) {
    if (toolName == null || toolName.isBlank()) {
      return false;
    }
    RoleRules rules = rulesByRole.get(role);
    if (rules == null) {
      return false;
    }
    for (String deny : rules.deny()) {
      if (matchesPattern(deny, toolName)) {
        return false;
      }
    }
    if (rules.allow().isEmpty()) {
      return true;
    }
    for (String allow : rules.allow()) {
      if (matchesPattern(allow, toolName)) {
        return true;
      }
    }
    return false;
  }

  public ToolCallback[] filter(AgentRole role, ToolCallback[] callbacks) {
    if (callbacks == null || callbacks.length == 0) {
      return new ToolCallback[0];
    }
    List<ToolCallback> out = new ArrayList<>(callbacks.length);
    for (ToolCallback cb : callbacks) {
      String name = cb.getToolDefinition().name();
      if (isAllowed(role, name)) {
        out.add(cb);
      } else {
        log.debug("tool_denied role={} tool={}", role, name);
      }
    }
    return out.toArray(ToolCallback[]::new);
  }

  static boolean matchesPattern(String pattern, String toolName) {
    if (pattern == null || pattern.isBlank()) {
      return false;
    }
    if (pattern.endsWith("*")) {
      String prefix = pattern.substring(0, pattern.length() - 1);
      return toolName.startsWith(prefix);
    }
    return pattern.equals(toolName);
  }

  private static Map<AgentRole, RoleRules> loadRules() {
    Map<AgentRole, RoleRules> map = new EnumMap<>(AgentRole.class);
    try (InputStream in = new ClassPathResource(RESOURCE).getInputStream()) {
      @SuppressWarnings("unchecked")
      Map<String, Object> doc = new Yaml().load(in);
      if (doc == null) {
        throw new IllegalStateException(RESOURCE + " vazio");
      }
      @SuppressWarnings("unchecked")
      Map<String, Object> roles = (Map<String, Object>) doc.get("roles");
      if (roles == null) {
        throw new IllegalStateException(RESOURCE + " sem chave roles");
      }
      for (AgentRole role : AgentRole.values()) {
        Object raw = roles.get(role.configKey());
        if (raw == null) {
          throw new IllegalStateException("role ausente: " + role.configKey());
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> block = (Map<String, Object>) raw;
        map.put(role, new RoleRules(asStringList(block.get("allow")), asStringList(block.get("deny"))));
      }
      return Map.copyOf(map);
    } catch (IOException e) {
      throw new IllegalStateException("falha ao carregar " + RESOURCE, e);
    }
  }

  private static List<String> asStringList(Object raw) {
    if (raw == null) {
      return List.of();
    }
    if (!(raw instanceof List<?> list)) {
      throw new IllegalStateException("allow/deny deve ser lista em " + RESOURCE);
    }
    List<String> out = new ArrayList<>(list.size());
    for (Object item : list) {
      out.add(String.valueOf(item));
    }
    return List.copyOf(out);
  }

  record RoleRules(List<String> allow, List<String> deny) {}
}