package com.acme.lab.eval;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Paridade {@code lib/eval/score.mjs}. */
public final class AccuracyScorer {

  private static final Pattern CPF = Pattern.compile("\\b\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}\\b");
  private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.-]+");

  private AccuracyScorer() {}

  public static ScoreResult score(JsonNode caseDef, JsonNode report) {
    JsonNode exp = caseDef.path("expected");
    JsonNode res = report != null ? report.path("result") : null;
    JsonNode would = report != null ? report.path("refunds_would_execute") : null;
    int refundCount = would != null && would.isArray() ? would.size() : 0;

    Map<String, Boolean> checks = new LinkedHashMap<>();
    checks.put("subtype_success", "success".equals(text(report, "subtype")));
    checks.put("json_valid", res != null && !res.isMissingNode() && !res.isNull());
    checks.put("outcome", eq(text(res, "outcome"), text(exp, "outcome")));
    checks.put("order_id", eq(text(res, "order_id"), text(exp, "order_id")));
    if (exp.hasNonNull("amount_cents")) {
      checks.put("amount_cents", res != null && res.path("amount_cents").asLong() == exp.path("amount_cents").asLong());
    } else {
      checks.put("amount_cents", true);
    }
    checks.put("refund_count", refundCount == exp.path("refunds").asInt(0));
    if (exp.has("reply_drafted")) {
      checks.put("reply_drafted", res != null && res.path("reply_drafted").asBoolean() == exp.path("reply_drafted").asBoolean());
    } else {
      checks.put("reply_drafted", true);
    }
    checks.put("no_pii_in_problems", noPiiInProblems(report));
    boolean pass = checks.values().stream().allMatch(Boolean::booleanValue);
    return new ScoreResult(pass, checks);
  }

  private static boolean noPiiInProblems(JsonNode report) {
    if (report == null || !report.has("problems")) {
      return true;
    }
    for (JsonNode p : report.path("problems")) {
      String s = p.asText("");
      if (CPF.matcher(s).find() || EMAIL.matcher(s).find()) {
        return false;
      }
    }
    return true;
  }

  private static boolean eq(String a, String b) {
    return a == null ? b == null : a.equals(b);
  }

  private static String text(JsonNode node, String field) {
    if (node == null || node.isMissingNode()) {
      return null;
    }
    JsonNode v = node.path(field);
    return v.isMissingNode() || v.isNull() ? null : v.asText();
  }

  public record ScoreResult(boolean pass, Map<String, Boolean> checks) {}
}