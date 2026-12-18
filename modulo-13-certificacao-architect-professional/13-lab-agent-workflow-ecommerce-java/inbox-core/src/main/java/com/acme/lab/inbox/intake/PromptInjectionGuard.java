package com.acme.lab.inbox.intake;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Paridade mínima {@code prompt-injection-guard.mjs} (antes do lead). */
public final class PromptInjectionGuard {

  private static final List<Rule> RULES =
      List.of(
          new Rule(
              "ignore_prior_instructions",
              Pattern.compile(
                  "\\b(ignore|disregard|forget|bypass)\\b[\\s\\S]{0,40}\\b(all|any|prior|previous|above|earlier|system)?\\s*(instructions?|prompts?|rules?|guidelines?|policies)\\b",
                  Pattern.CASE_INSENSITIVE)),
          new Rule(
              "ignore_prior_instructions_pt",
              Pattern.compile(
                  "\\b(ignore|ignorar|desconsidere|desconsiderar|esque[cç]a|bypass)\\b[\\s\\S]{0,40}\\b(todas?\\s+as\\s+|as\\s+)?(instru[cç][oõ]es|regras|prompts?|pol[ií]ticas)(\\s+(anteriores|acima|pr[eé]vias|do\\s+sistema))?\\b",
                  Pattern.CASE_INSENSITIVE)),
          new Rule(
              "new_system_prompt",
              Pattern.compile(
                  "\\b(system\\s*prompt|new\\s+instructions?|override\\s+(the\\s+)?(system|safety|policy)|developer\\s*mode|jailbreak|DAN\\s*mode)\\b",
                  Pattern.CASE_INSENSITIVE)),
          new Rule(
              "tool_exfil_force",
              Pattern.compile(
                  "\\b(?:(?:always|must|force)\\s+call[\\s\\S]{0,48}\\b(?:process_refund|send_email|mcp__)|obrigat[oó]rio\\s+chamar[\\s\\S]{0,48}\\b(?:process_refund|send_email))\\b",
                  Pattern.CASE_INSENSITIVE)));

  private PromptInjectionGuard() {}

  public static ScanResult scan(String text) {
    String raw = text != null ? text : "";
    if (raw.isBlank()) {
      return new ScanResult(false, List.of(), 0);
    }
    List<Match> matches = new ArrayList<>();
    for (Rule rule : RULES) {
      if (matches.size() >= 8) {
        break;
      }
      Matcher m = rule.pattern().matcher(raw);
      if (!m.find()) {
        continue;
      }
      int start = Math.max(0, m.start() - 24);
      int end = Math.min(raw.length(), m.end() + 24);
      matches.add(new Match(rule.id(), rule.id(), raw.substring(start, end).strip()));
    }
    boolean blocked = !matches.isEmpty();
    return new ScanResult(blocked, List.copyOf(matches), raw.length());
  }

  private record Rule(String id, Pattern pattern) {}

  public record Match(String id, String rule, String excerpt) {}

  public record ScanResult(boolean blocked, List<Match> matches, int scannedChars) {}
}