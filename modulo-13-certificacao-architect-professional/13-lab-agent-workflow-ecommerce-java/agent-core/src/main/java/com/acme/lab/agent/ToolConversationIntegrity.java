package com.acme.lab.agent;

import com.acme.lab.observability.CaseAuditLogger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;

/**
 * Garante paridade com histórico explícito do {@code ToolCallingManager}: cada {@code tool_use} com id
 * único e {@code tool_result} referenciando ids válidos (evita 400 Anthropic por id duplicado/reused).
 */
public final class ToolConversationIntegrity {

  private static final Logger log = LoggerFactory.getLogger(ToolConversationIntegrity.class);

  private ToolConversationIntegrity() {}

  public static List<Message> ensureHistoryIntegrity(
      List<Message> history,
      List<String> problems,
      int turn,
      CaseAuditLogger audit) {
    Scan scan = scan(history);
    if (scan.ok()) {
      return history;
    }
    if (scan.duplicateToolCallIds()) {
      log.warn("tool_call_id_renormalize turn={} issues={}", turn, scan.problems());
      List<Message> fixed = renormalizeToolCallIds(history);
      Scan again = scan(fixed);
      if (again.ok()) {
        audit.caseEnd(Map.of("phase", "tool_call_id_renormalized", "turn", turn));
        return fixed;
      }
      history = fixed;
      scan = again;
    }
    for (String p : scan.problems()) {
      problems.add("history_turn_" + turn + ": " + p);
    }
    return history;
  }

  public record Scan(boolean ok, boolean duplicateToolCallIds, List<String> problems) {}

  public static Scan scan(List<Message> messages) {
    List<String> problems = new ArrayList<>();
    boolean dup = false;
    Set<String> allCallIds = new HashSet<>();

    for (int mi = 0; mi < messages.size(); mi++) {
      Message m = messages.get(mi);
      if (m instanceof AssistantMessage am && am.hasToolCalls()) {
        Set<String> inMessage = new HashSet<>();
        for (AssistantMessage.ToolCall tc : am.getToolCalls()) {
          String id = tc.id();
          if (id == null || id.isBlank()) {
            problems.add("assistant_message[" + mi + "] tool_call sem id: " + tc.name());
            dup = true;
            continue;
          }
          if (!inMessage.add(id)) {
            problems.add("assistant_message[" + mi + "] tool_call id duplicado: " + id);
            dup = true;
          }
          allCallIds.add(id);
        }
      }
      if (m instanceof ToolResponseMessage trm) {
        for (ToolResponseMessage.ToolResponse tr : trm.getResponses()) {
          String id = tr.id();
          if (id == null || id.isBlank()) {
            problems.add("tool_response_message[" + mi + "] sem id: " + tr.name());
            continue;
          }
          if (!allCallIds.contains(id)) {
            problems.add("tool_response_message[" + mi + "] id órfão: " + id);
          }
        }
      }
    }
    boolean ok = problems.isEmpty();
    return new Scan(ok, dup, List.copyOf(problems));
  }

  /**
   * Reatribui ids duplicados/vazios no assistente e alinha {@link ToolResponseMessage} seguinte por posição.
   */
  public static List<Message> renormalizeToolCallIds(List<Message> messages) {
    List<Message> out = new ArrayList<>(messages.size());
    for (int mi = 0; mi < messages.size(); mi++) {
      Message m = messages.get(mi);
      if (!(m instanceof AssistantMessage am) || !am.hasToolCalls()) {
        out.add(m);
        continue;
      }
      List<AssistantMessage.ToolCall> fixed = new ArrayList<>();
      Set<String> seen = new HashSet<>();
      List<String> orderedIds = new ArrayList<>();
      int i = 0;
      for (AssistantMessage.ToolCall tc : am.getToolCalls()) {
        String id = tc.id();
        if (id == null || id.isBlank() || seen.contains(id)) {
          id = "lab-tc-" + mi + "-" + i;
        }
        seen.add(id);
        orderedIds.add(id);
        fixed.add(new AssistantMessage.ToolCall(id, tc.type(), tc.name(), tc.arguments()));
        i++;
      }
      out.add(
          AssistantMessage.builder()
              .content(am.getText())
              .properties(am.getMetadata())
              .toolCalls(fixed)
              .media(am.getMedia())
              .build());

      if (mi + 1 < messages.size() && messages.get(mi + 1) instanceof ToolResponseMessage trm) {
        List<ToolResponseMessage.ToolResponse> responses = trm.getResponses();
        List<ToolResponseMessage.ToolResponse> aligned = new ArrayList<>();
        for (int r = 0; r < responses.size(); r++) {
          ToolResponseMessage.ToolResponse tr = responses.get(r);
          String id = r < orderedIds.size() ? orderedIds.get(r) : tr.id();
          aligned.add(new ToolResponseMessage.ToolResponse(id, tr.name(), tr.responseData()));
        }
        out.add(ToolResponseMessage.builder().responses(aligned).metadata(trm.getMetadata()).build());
        mi++;
      }
    }
    return out;
  }
}