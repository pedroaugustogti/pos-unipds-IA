package com.acme.lab.inbox.support;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class EmlTextExtractor {

  private static final Pattern SUBJECT = Pattern.compile("(?im)^Subject:\\s*(.+)$");

  private EmlTextExtractor() {}

  /** Resumo mínimo para {@code content_extract} (fase posterior: mailparser). */
  public static String extractReadable(String rawMime) {
    if (rawMime == null || rawMime.isBlank()) {
      return "";
    }
    Matcher m = SUBJECT.matcher(rawMime);
    String subject = m.find() ? m.group(1).trim() : "(sem subject)";
    int bodyStart = rawMime.indexOf("\n\n");
    String body =
        bodyStart >= 0 && bodyStart + 2 < rawMime.length()
            ? rawMime.substring(bodyStart + 2).strip()
            : "";
    if (body.length() > 4000) {
      body = body.substring(0, 4000) + "…";
    }
    return "Subject: " + subject + "\n\n" + body;
  }
}