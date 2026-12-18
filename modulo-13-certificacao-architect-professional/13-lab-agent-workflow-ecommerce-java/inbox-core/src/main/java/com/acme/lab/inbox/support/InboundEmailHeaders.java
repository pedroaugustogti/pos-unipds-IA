package com.acme.lab.inbox.support;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Headers RFC do .eml (paridade {@code email-inbound.mjs}). */
public final class InboundEmailHeaders {

  private static final Pattern FROM_ANGLE =
      Pattern.compile("From:\\s*[^<\\n]*<([^>\\s]+@[^>\\s]+)>", Pattern.CASE_INSENSITIVE);
  private static final Pattern FROM_BARE =
      Pattern.compile("From:\\s*([^\\s<]+@[^\\s>]+)", Pattern.CASE_INSENSITIVE);
  private static final Pattern SUBJECT = Pattern.compile("Subject:\\s*(.+)$", Pattern.MULTILINE);
  private static final Pattern MESSAGE_ID =
      Pattern.compile("Message-Id?:\\s*(.+)$", Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);

  private InboundEmailHeaders() {}

  public static String extractFromAddress(String raw) {
    if (raw == null) {
      return null;
    }
    Matcher angle = FROM_ANGLE.matcher(raw);
    if (angle.find()) {
      return angle.group(1).toLowerCase();
    }
    Matcher bare = FROM_BARE.matcher(raw);
    return bare.find() ? bare.group(1).toLowerCase() : null;
  }

  public static String extractSubject(String raw) {
    if (raw == null) {
      return null;
    }
    Matcher m = SUBJECT.matcher(raw);
    return m.find() ? m.group(1).trim() : null;
  }

  public static String extractMessageId(String raw) {
    if (raw == null) {
      return null;
    }
    Matcher m = MESSAGE_ID.matcher(raw);
    if (!m.find()) {
      return null;
    }
    String id = m.group(1).trim().replaceAll("\\s+", "");
    if (id.startsWith("<") && id.endsWith(">")) {
      return id;
    }
    return "<" + id.replaceAll("^<|>$", "") + ">";
  }
}