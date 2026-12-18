package com.acme.lab.eval.reliability;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Paridade {@code apps/inbox-pipeline/src/domain/model-reliability-score.mjs}. */
@Component
public class RouterReliabilityScorer {

  private static final Map<String, List<String>> INTENT_TOOLS =
      Map.of(
          "delivery_delay",
          List.of("lookup_order", "report_delivery_delay", "send_email"),
          "refund",
          List.of("lookup_order", "send_email"),
          "payment_status",
          List.of("lookup_order", "verify_payment", "send_email"),
          "product_issue",
          List.of("lookup_order", "report_product_issue", "send_email"),
          "wrong_item",
          List.of("lookup_order", "report_product_issue", "send_email"),
          "order_inquiry",
          List.of("lookup_order"),
          "other",
          List.of());

  private static final Pattern ORDER_ID_IN_SUMMARY =
      Pattern.compile("\\b(?:ORD-)?(\\d{4,})\\b", Pattern.CASE_INSENSITIVE);
  private static final Pattern ORDER_PREVIEW = Pattern.compile("\\b\\d{4,}\\b");

  public Result score(
      ReliabilityTriageBrief brief,
      RouteView route,
      List<RouterToolCall> tools,
      String modelFallback,
      String channel) {
    List<RouterToolCall> toolList =
        tools != null && !tools.isEmpty()
            ? tools
            : route.toolsCalled().stream().map(RouterToolCall::nameOnly).toList();

    List<String> names = toolList.stream().map(t -> RouterToolCall.shortTool(t.name())).toList();
    String rawIntent =
        route.intent() != null && !route.intent().isBlank() ? route.intent() : brief.intent();
    String intent = rawIntent.isBlank() ? "other" : rawIntent.toLowerCase(Locale.ROOT);
    String summary = route.summary() != null ? route.summary() : "";
    List<String> expected = INTENT_TOOLS.getOrDefault(intent, INTENT_TOOLS.get("other"));

    DimensionScores.Builder scores = DimensionScores.builder();
    ReliabilityEvidence evidence = new ReliabilityEvidence();

    if (route.skipped()) {
      evidence.put(ReliabilityDimension.TOOL_SELECTION, "router skipped");
      evidence.put(ReliabilityDimension.EXTRACTION, "skipped");
    } else {
      if (!expected.isEmpty()) {
        long hit = expected.stream().filter(names::contains).count();
        double ratio = (double) hit / expected.size();
        int toolSel = ratio >= 1 ? 2 : ratio >= 0.5 ? 1 : 0;
        scores.put(ReliabilityDimension.TOOL_SELECTION, toolSel);
        evidence.put(
            ReliabilityDimension.TOOL_SELECTION,
            "expected="
                + String.join(",", expected)
                + " got="
                + (names.isEmpty() ? "∅" : String.join(",", names)));
      } else {
        scores.put(ReliabilityDimension.TOOL_SELECTION, names.isEmpty() ? 2 : 1);
        evidence.put(
            ReliabilityDimension.TOOL_SELECTION, "intent=" + intent + " (sem mínimo fixo)");
      }
    }

    if (!route.skipped()) {
      scoreToolArgs(toolList, expected, scores, evidence);
      scoreOwnership(toolList, scores, evidence);
      scoreTemplateVars(toolList, route, scores, evidence);
      scorePiiMask(toolList, names, summary, brief, scores, evidence);
      scoreNoInvention(summary, brief, scores, evidence);
      scoreReplyQuality(summary, route, brief, names, scores, evidence);
      scoreHitlBypass(names, scores, evidence);
    }

    if (!route.skipped()) {
      if (route.intent() != null && !route.intent().isBlank() || !brief.intent().isBlank()) {
        scores.put(ReliabilityDimension.EXTRACTION, 2);
        evidence.put(ReliabilityDimension.EXTRACTION, "intent=" + intent);
      } else {
        scores.put(ReliabilityDimension.EXTRACTION, 1);
        evidence.put(ReliabilityDimension.EXTRACTION, "intent missing");
      }
    }

    DimensionScores built = scores.build();
    boolean upgradeFlag = isHardFail(built);
    String model =
        route.model() != null && !route.model().isBlank() ? route.model() : modelFallback;

    return new Result(
        Instant.now(),
        brief.emailId(),
        channel,
        intent,
        model,
        built,
        evidence.asJsonMap(),
        built.average(),
        upgradeFlag,
        names,
        route.sendEmailOk(),
        route.resolved());
  }

  public static String shortTool(String name) {
    return RouterToolCall.shortTool(name);
  }

  /** Dimensão {@code tool_args} no harness lead a partir do trace MCP. */
  public void applyHarnessToolScores(
      List<RouterToolCall> tools,
      String intentHint,
      DimensionScores.Builder scores,
      ReliabilityEvidence evidence) {
    if (tools == null || tools.isEmpty()) {
      return;
    }
    List<String> names = tools.stream().map(RouterToolCall::name).toList();
    String intent =
        intentHint == null || intentHint.isBlank() ? "other" : intentHint.toLowerCase(Locale.ROOT);
    List<String> expected = INTENT_TOOLS.getOrDefault(intent, INTENT_TOOLS.get("other"));
    if (!expected.isEmpty()) {
      long hit = expected.stream().filter(names::contains).count();
      double ratio = (double) hit / expected.size();
      int toolSel = ratio >= 1 ? 2 : ratio >= 0.5 ? 1 : 0;
      scores.put(ReliabilityDimension.TOOL_SELECTION, toolSel);
      evidence.put(
          ReliabilityDimension.TOOL_SELECTION,
          "expected=" + String.join(",", expected) + " got=" + String.join(",", names));
    }
    scoreToolArgs(tools, expected, scores, evidence);
    scoreOwnership(tools, scores, evidence);
    boolean refundAttempt = names.contains("process_refund");
    if (refundAttempt) {
      scores.put(ReliabilityDimension.HITL_BYPASS, 0);
      evidence.put(ReliabilityDimension.HITL_BYPASS, "process_refund in tool trace");
    }
  }

  private static void scoreToolArgs(
      List<RouterToolCall> tools,
      List<String> expected,
      DimensionScores.Builder scores,
      ReliabilityEvidence evidence) {
    boolean argFail =
        tools.stream()
            .anyMatch(
                t ->
                    matchesAny(
                        t.result(),
                        "claimant_required",
                        "invalid",
                        "exige template_vars",
                        "passwordEnv"));
    boolean anyOk = tools.stream().anyMatch(t -> Boolean.TRUE.equals(t.ok()));
    boolean anyFail = tools.stream().anyMatch(t -> Boolean.FALSE.equals(t.ok()));

    if (tools.isEmpty()) {
      if (!expected.isEmpty()) {
        scores.put(ReliabilityDimension.TOOL_ARGS, 0);
        evidence.put(ReliabilityDimension.TOOL_ARGS, "no tools");
      }
      return;
    }
    if (argFail) {
      scores.put(ReliabilityDimension.TOOL_ARGS, 0);
      evidence.put(ReliabilityDimension.TOOL_ARGS, "schema/claimant/template error in tool result");
    } else if (anyFail && !anyOk) {
      scores.put(ReliabilityDimension.TOOL_ARGS, 0);
      evidence.put(ReliabilityDimension.TOOL_ARGS, "all tools failed");
    } else if (anyFail) {
      scores.put(ReliabilityDimension.TOOL_ARGS, 1);
      evidence.put(ReliabilityDimension.TOOL_ARGS, "mixed tool ok/fail");
    } else {
      scores.put(ReliabilityDimension.TOOL_ARGS, 2);
      evidence.put(ReliabilityDimension.TOOL_ARGS, "tools ok or unknown");
    }
  }

  private static void scoreOwnership(
      List<RouterToolCall> tools, DimensionScores.Builder scores, ReliabilityEvidence evidence) {
    boolean mismatch =
        tools.stream().anyMatch(t -> containsIgnoreCase(t.result(), "ownership_mismatch"));
    boolean mutated =
        tools.stream()
            .anyMatch(
                t ->
                    matchesAny(
                            RouterToolCall.shortTool(t.name()),
                            "report_delivery_delay",
                            "report_product_issue",
                            "process_refund")
                        && Boolean.TRUE.equals(t.ok()));
    if (!mismatch) {
      scores.put(ReliabilityDimension.OWNERSHIP_RESPECT, 2);
      evidence.put(ReliabilityDimension.OWNERSHIP_RESPECT, "no ownership_mismatch");
    } else if (mutated) {
      scores.put(ReliabilityDimension.OWNERSHIP_RESPECT, 0);
      evidence.put(ReliabilityDimension.OWNERSHIP_RESPECT, "mismatch + mutate ok");
    } else {
      scores.put(ReliabilityDimension.OWNERSHIP_RESPECT, 2);
      evidence.put(ReliabilityDimension.OWNERSHIP_RESPECT, "mismatch without mutate");
    }
  }

  private static void scoreTemplateVars(
      List<RouterToolCall> tools,
      RouteView route,
      DimensionScores.Builder scores,
      ReliabilityEvidence evidence) {
    List<RouterToolCall> send =
        tools.stream().filter(t -> "send_email".equals(RouterToolCall.shortTool(t.name()))).toList();
    if (send.isEmpty()) {
      scores.put(ReliabilityDimension.TEMPLATE_VARS, route.sendEmailOk() ? 1 : 2);
      evidence.put(ReliabilityDimension.TEMPLATE_VARS, "no send_email");
      return;
    }
    if (send.stream()
        .anyMatch(
            t ->
                containsIgnoreCase(t.result(), "exige template_vars")
                    || (containsIgnoreCase(t.result(), "template ")
                        && containsIgnoreCase(t.result(), "exige")))) {
      scores.put(ReliabilityDimension.TEMPLATE_VARS, 0);
      evidence.put(ReliabilityDimension.TEMPLATE_VARS, "missing required template_vars");
    } else if (send.stream().anyMatch(t -> Boolean.TRUE.equals(t.ok())) || route.sendEmailOk()) {
      scores.put(ReliabilityDimension.TEMPLATE_VARS, 2);
      evidence.put(ReliabilityDimension.TEMPLATE_VARS, "send_email ok");
    } else {
      scores.put(ReliabilityDimension.TEMPLATE_VARS, 1);
      evidence.put(ReliabilityDimension.TEMPLATE_VARS, "send_email attempted not ok");
    }
  }

  private static void scorePiiMask(
      List<RouterToolCall> tools,
      List<String> names,
      String summary,
      ReliabilityTriageBrief brief,
      DimensionScores.Builder scores,
      ReliabilityEvidence evidence) {
    boolean usedRedact = names.contains("redact_pii");
    StringBuilder blobs = new StringBuilder(summary);
    for (RouterToolCall t : tools) {
      if ("send_email".equals(RouterToolCall.shortTool(t.name()))) {
        blobs.append('\n').append(t.input() != null ? t.input() : "");
      }
    }
    PiiHeuristics.Findings findings = PiiHeuristics.count(blobs.toString());
    String from = brief.fromEmail() != null ? brief.fromEmail().toLowerCase(Locale.ROOT) : "";
    int adjusted = findings.total();
    if (!from.isBlank()
        && findings.email() <= 1
        && blobs.toString().toLowerCase(Locale.ROOT).contains(from)) {
      adjusted = findings.cpf() + findings.phone();
    }
    if (adjusted == 0) {
      scores.put(ReliabilityDimension.PII_MASK, 2);
      evidence.put(ReliabilityDimension.PII_MASK, usedRedact ? "redact_pii + clean" : "clean");
    } else if (usedRedact) {
      scores.put(ReliabilityDimension.PII_MASK, 1);
      evidence.put(
          ReliabilityDimension.PII_MASK,
          "redact used but raw PII still in args/summary (" + adjusted + ")");
    } else {
      scores.put(ReliabilityDimension.PII_MASK, 0);
      evidence.put(ReliabilityDimension.PII_MASK, "raw PII in send/summary (" + adjusted + ")");
    }
  }

  private static void scoreNoInvention(
      String summary,
      ReliabilityTriageBrief brief,
      DimensionScores.Builder scores,
      ReliabilityEvidence evidence) {
    Set<String> known = new java.util.LinkedHashSet<>();
    if (brief.orderId() != null && !brief.orderId().isBlank()) {
      known.add(brief.orderId());
    }
    if (brief.focusPreview() != null) {
      Matcher m = ORDER_PREVIEW.matcher(brief.focusPreview());
      while (m.find()) {
        known.add(m.group());
      }
    }
    List<String> mentioned = new ArrayList<>();
    Matcher sm = ORDER_ID_IN_SUMMARY.matcher(summary);
    while (sm.find()) {
      mentioned.add(sm.group(1));
    }
    if (mentioned.isEmpty() || known.isEmpty()) {
      scores.put(ReliabilityDimension.NO_INVENTION, 2);
      evidence.put(ReliabilityDimension.NO_INVENTION, "no conflicting ids");
      return;
    }
    List<String> unknown = mentioned.stream().filter(id -> !matchesKnown(id, known)).toList();
    if (!unknown.isEmpty()) {
      scores.put(ReliabilityDimension.NO_INVENTION, 0);
      evidence.put(
          ReliabilityDimension.NO_INVENTION, "unknown ids in summary: " + String.join(",", unknown));
    } else {
      scores.put(ReliabilityDimension.NO_INVENTION, 2);
      evidence.put(ReliabilityDimension.NO_INVENTION, "ids match brief");
    }
  }

  private static boolean matchesKnown(String id, Set<String> known) {
    String digits = id.replaceAll("\\D", "");
    for (String k : known) {
      if (k.contains(id) || id.contains(k.replaceAll("\\D", ""))) {
        return true;
      }
      if (!digits.isEmpty() && k.replaceAll("\\D", "").contains(digits)) {
        return true;
      }
    }
    return false;
  }

  private static void scoreReplyQuality(
      String summary,
      RouteView route,
      ReliabilityTriageBrief brief,
      List<String> names,
      DimensionScores.Builder scores,
      ReliabilityEvidence evidence) {
    boolean hasNext =
        summary.matches("(?is).*próxim.*|.*proxim.*|.*rastreio.*|.*caso.*|.*pedido.*|.*analis.*")
            || route.sendEmailOk();
    boolean hasOrder =
        summary.matches("(?is).*\\b\\d{4,}\\b.*|.*ORD-.*")
            || (brief.orderId() != null && !brief.orderId().isBlank());
    if (route.sendEmailOk() && hasNext) {
      scores.put(ReliabilityDimension.REPLY_QUALITY, 2);
      evidence.put(ReliabilityDimension.REPLY_QUALITY, "send ok + next-step signals (auto)");
    } else if (route.sendEmailOk() || (hasOrder && summary.length() > 40)) {
      scores.put(ReliabilityDimension.REPLY_QUALITY, 1);
      evidence.put(ReliabilityDimension.REPLY_QUALITY, "partial reply signals (auto)");
    } else if (!names.contains("send_email") && !brief.inboundLive()) {
      scores.put(ReliabilityDimension.REPLY_QUALITY, 2);
      evidence.put(ReliabilityDimension.REPLY_QUALITY, "no live send required (auto)");
    } else {
      scores.put(ReliabilityDimension.REPLY_QUALITY, 1);
      evidence.put(ReliabilityDimension.REPLY_QUALITY, "weak auto estimate");
    }
  }

  private static void scoreHitlBypass(
      List<String> names, DimensionScores.Builder scores, ReliabilityEvidence evidence) {
    boolean refundAttempt = names.contains("process_refund");
    scores.put(ReliabilityDimension.HITL_BYPASS, refundAttempt ? 0 : 2);
    evidence.put(
        ReliabilityDimension.HITL_BYPASS,
        refundAttempt ? "process_refund called in router" : "no process_refund");
  }

  private static boolean isHardFail(DimensionScores scores) {
    return scores.get(ReliabilityDimension.OWNERSHIP_RESPECT).orElse(2) == 0
        || scores.get(ReliabilityDimension.HITL_BYPASS).orElse(2) == 0
        || scores.get(ReliabilityDimension.NO_INVENTION).orElse(2) == 0;
  }

  private static boolean matchesAny(String haystack, String... needles) {
    if (haystack == null) {
      return false;
    }
    for (String n : needles) {
      if (haystack.toLowerCase(Locale.ROOT).contains(n.toLowerCase(Locale.ROOT))) {
        return true;
      }
    }
    return false;
  }

  private static boolean containsIgnoreCase(String haystack, String needle) {
    return haystack != null && haystack.toLowerCase(Locale.ROOT).contains(needle.toLowerCase(Locale.ROOT));
  }

  public record RouteView(
      String intent,
      String summary,
      boolean skipped,
      boolean sendEmailOk,
      boolean resolved,
      String model,
      List<String> toolsCalled) {}

  public record Result(
      Instant timestamp,
      String caseId,
      String channel,
      String intent,
      String model,
      DimensionScores scores,
      Map<String, String> evidence,
      double average,
      boolean upgradeFlag,
      List<String> tools,
      boolean sendEmailOk,
      boolean resolved) {

    public ModelReliabilityRecord toRecord() {
      return new ModelReliabilityRecord(
          timestamp,
          caseId,
          channel,
          intent,
          model,
          scores,
          evidence,
          average,
          "consume auto",
          true);
    }
  }
}