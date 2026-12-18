package com.acme.lab.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;

/**
 * Reduz tokens após {@code conversationHistory()}: trunca corpos de {@code tool_result} e injeta
 * rollup determinístico de ids (sem LLM extra; paridade espírito {@code compactBrief} do router).
 */
public final class LeadHistoryCompactor {

  private static final Pattern ORD = Pattern.compile("\\b(ORD-\\d+)\\b", Pattern.CASE_INSENSITIVE);

  private LeadHistoryCompactor() {}

  public record CompactResult(List<Message> messages, String rollupSummary, int truncatedToolResults) {}

  public static CompactResult compact(
      List<Message> history,
      int turn,
      int maxToolResultChars,
      boolean rollupEnabled,
      ObjectMapper objectMapper) {
    if (history == null || history.isEmpty()) {
      return new CompactResult(List.of(), "", 0);
    }
    String rollup = buildRollup(history, objectMapper);
    int truncated = 0;
    List<Message> rebuilt = new ArrayList<>();
    for (int i = 0; i < history.size(); i++) {
      Message m = history.get(i);
      if (i == 0) {
        rebuilt.add(m);
        if (rollupEnabled && turn >= 2 && rollup != null && !rollup.isBlank()) {
          rebuilt.add(
              new UserMessage(
                  """
                  (Resumo compacto do que as tools já revelaram — reutilize estes ids; \
                  evite lookup repetido sem motivo)
                  """
                      + rollup));
        }
        continue;
      }
      if (m instanceof ToolResponseMessage trm && maxToolResultChars > 0) {
        TruncatedToolResponse pair = truncateToolResponse(trm, maxToolResultChars);
        if (pair.truncated()) {
          truncated++;
        }
        rebuilt.add(pair.message());
      } else {
        rebuilt.add(m);
      }
    }
    return new CompactResult(List.copyOf(rebuilt), rollup, truncated);
  }

  private record TruncatedToolResponse(ToolResponseMessage message, boolean truncated) {}

  private static TruncatedToolResponse truncateToolResponse(ToolResponseMessage trm, int maxChars) {
    boolean changed = false;
    List<ToolResponseMessage.ToolResponse> out = new ArrayList<>();
    for (ToolResponseMessage.ToolResponse tr : trm.getResponses()) {
      String body = tr.responseData();
      if (body != null && body.length() > maxChars) {
        body = body.substring(0, maxChars) + "…[truncated " + (body.length() - maxChars) + " chars]";
        changed = true;
      }
      out.add(new ToolResponseMessage.ToolResponse(tr.id(), tr.name(), body));
    }
    if (!changed) {
      return new TruncatedToolResponse(trm, false);
    }
    return new TruncatedToolResponse(
        ToolResponseMessage.builder().responses(out).metadata(trm.getMetadata()).build(), true);
  }

  static String buildRollup(List<Message> history, ObjectMapper objectMapper) {
    Set<String> orders = new LinkedHashSet<>();
    Set<String> customers = new LinkedHashSet<>();
    Set<String> tools = new LinkedHashSet<>();
    Map<String, String> snippets = new LinkedHashMap<>();

    for (Message m : history) {
      if (!(m instanceof ToolResponseMessage trm)) {
        continue;
      }
      for (ToolResponseMessage.ToolResponse tr : trm.getResponses()) {
        tools.add(tr.name());
        String body = tr.responseData() != null ? tr.responseData() : "";
        extractJsonFields(body, objectMapper, orders, customers);
        Matcher ord = ORD.matcher(body);
        while (ord.find()) {
          orders.add(ord.group(1).toUpperCase());
        }
        if (body.length() > 120) {
          snippets.putIfAbsent(tr.name(), body.substring(0, 120).strip() + "…");
        }
      }
    }
    if (orders.isEmpty() && customers.isEmpty() && tools.isEmpty()) {
      return "";
    }
    StringBuilder sb = new StringBuilder();
    sb.append("```json\n");
    Map<String, Object> rollup = new LinkedHashMap<>();
    rollup.put("order_ids", List.copyOf(orders));
    rollup.put("customer_ids", List.copyOf(customers));
    rollup.put("tools_called", List.copyOf(tools));
    rollup.put("tool_snippets", snippets);
    try {
      sb.append(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(rollup));
    } catch (Exception e) {
      sb.append(rollup);
    }
    sb.append("\n```");
    return sb.toString();
  }

  private static void extractJsonFields(
      String body,
      ObjectMapper objectMapper,
      Set<String> orders,
      Set<String> customers) {
    try {
      JsonNode node = objectMapper.readTree(body);
      addIfPresent(node, "order_id", orders);
      addIfPresent(node, "order_number", orders);
      addIfPresent(node, "customer_id", customers);
      if (node.has("order") && node.get("order").isObject()) {
        addIfPresent(node.get("order"), "order_id", orders);
        addIfPresent(node.get("order"), "order_number", orders);
      }
    } catch (Exception ignored) {
      // body não-JSON: regex ORD já cobre
    }
  }

  private static void addIfPresent(JsonNode node, String field, Set<String> target) {
    if (node != null && node.has(field) && !node.get(field).isNull()) {
      String v = node.get(field).asText().strip();
      if (!v.isEmpty()) {
        target.add(v);
      }
    }
  }
}