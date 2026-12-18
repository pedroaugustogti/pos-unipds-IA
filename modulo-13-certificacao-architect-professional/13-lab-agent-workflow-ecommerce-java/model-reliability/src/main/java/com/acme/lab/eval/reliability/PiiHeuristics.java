package com.acme.lab.eval.reliability;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Heurística PII (paridade simplificada de {@code mcp/src/lib/pii.mjs}). */
final class PiiHeuristics {

  private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.-]+");
  private static final Pattern CPF =
      Pattern.compile("\\b\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}\\b");
  private static final Pattern PHONE = Pattern.compile("\\b(?:\\+?55\\s?)?(?:\\(?\\d{2}\\)?\\s?)?\\d{4,5}-?\\d{4}\\b");

  private PiiHeuristics() {}

  static Findings count(String text) {
  if (text == null || text.isBlank()) {
      return new Findings(0, 0, 0);
    }
    return new Findings(countMatches(EMAIL, text), countMatches(CPF, text), countMatches(PHONE, text));
  }

  private static int countMatches(Pattern pattern, String text) {
    Matcher m = pattern.matcher(text);
    int n = 0;
    while (m.find()) {
      n++;
    }
    return n;
  }

  record Findings(int email, int cpf, int phone) {
    int total() {
      return email + cpf + phone;
    }
  }
}