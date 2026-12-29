package com.acme.lab.inbox.support;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Headers RFC do .eml (paridade {@code email-inbound.mjs}). */
public final class InboundEmailHeaders {

  private static final Pattern FROM_ANGLE =
      Pattern.compile("From:\\s*[^<\\n]*<([^>\\s]+@[^>\\s]+)>", Pattern.CASE_INSENSITIVE);
  private static final Pattern FROM_BARE =
      Pattern.compile("From:\\s*([^\\s<]+@[^\\s>]+)", Pattern.CASE_INSENSITIVE);
  private static final Pattern FROM_DISPLAY =
      Pattern.compile(
          "From:\\s*(?:\"([^\"]+)\"|([^<\\n]+?))\\s*<[^>]+@[^>]+>",
          Pattern.CASE_INSENSITIVE);
  private static final Pattern MESSAGE_ID_ANGLE = Pattern.compile("<([^<>]+)>");
  private static final Pattern MESSAGE_ID_ADDR = Pattern.compile("[^<>@\\s]+@[^<>@\\s]+");
  private static final Pattern HEADER_LINE =
      Pattern.compile("^([A-Za-z0-9-]+):\\s*(.*)$");
  private static final Pattern MIME_WORD =
      Pattern.compile("=\\?([^?]+)\\?([bBqQ])\\?([^?]+)\\?=");
  /** Subject falso visto em parte HTML/texto (nomes de headers encadeados). */
  private static final Pattern SPURIOUS_SUBJECT =
      Pattern.compile("(?i)resent-from|reply-to:cc|(?:^|:)(?:date|from|reply-to|cc|resent-date):");

  private InboundEmailHeaders() {}

  /** Nome exibido em {@code From: Nome <email>} (sem o endereço). */
  public static String extractFromDisplayName(String raw) {
    if (raw == null) {
      return null;
    }
    Matcher m = FROM_DISPLAY.matcher(raw);
    if (!m.find()) {
      return null;
    }
    String name = m.group(1) != null ? m.group(1) : m.group(2);
    if (name == null) {
      return null;
    }
    name = name.trim().replaceAll("^[\"']|[\"']$", "");
    return name.isBlank() ? null : name;
  }

  public static String extractFromAddress(String raw) {
    if (raw == null) {
      return null;
    }
    String headers = topLevelHeaderBlock(raw);
    Matcher angle = FROM_ANGLE.matcher(headers);
    if (angle.find()) {
      return angle.group(1).toLowerCase();
    }
    Matcher bare = FROM_BARE.matcher(headers);
    return bare.find() ? bare.group(1).toLowerCase() : null;
  }

  public static String extractSubject(String raw) {
    if (raw == null) {
      return null;
    }
    String value = headerValue(topLevelHeaderBlock(raw), "Subject");
    if (value == null || !isPlausibleSubject(value)) {
      return null;
    }
    return value;
  }

  static boolean isPlausibleSubject(String subject) {
    if (subject == null || subject.isBlank()) {
      return false;
    }
    String s = subject.trim();
    if (s.length() > 200) {
      return false;
    }
    return !SPURIOUS_SUBJECT.matcher(s).find();
  }

  private static String topLevelHeaderBlock(String raw) {
    String s = raw.replace("\r\n", "\n");
    int sep = s.indexOf("\n\n");
    return sep >= 0 ? s.substring(0, sep) : s;
  }

  private static String headerValue(String headerBlock, String name) {
    if (headerBlock == null || headerBlock.isBlank()) {
      return null;
    }
    String want = name.toLowerCase();
    StringBuilder value = null;
    for (String line : headerBlock.split("\n")) {
      Matcher m = HEADER_LINE.matcher(line);
      if (!m.matches()) {
        if (value != null && (line.startsWith(" ") || line.startsWith("\t"))) {
          value.append(' ').append(line.strip());
        }
        continue;
      }
      String field = m.group(1).toLowerCase();
      if (field.equals(want)) {
        value = new StringBuilder(m.group(2).strip());
      } else if (value != null) {
        break;
      }
    }
    if (value == null || value.isEmpty()) {
      return null;
    }
    return decodeMimeWords(value.toString().trim());
  }

  private static String decodeMimeWords(String value) {
    Matcher m = MIME_WORD.matcher(value);
    StringBuilder out = new StringBuilder();
    int pos = 0;
    while (m.find()) {
      out.append(value, pos, m.start());
      String enc = m.group(2);
      String text = m.group(3);
      if ("b".equalsIgnoreCase(enc)) {
        try {
          out.append(new String(java.util.Base64.getDecoder().decode(text), java.nio.charset.StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
          out.append(text);
        }
      } else {
        out.append(text.replace('_', ' '));
      }
      pos = m.end();
    }
    out.append(value.substring(pos));
    return out.toString();
  }

  /**
   * Message-ID do cabeçalho de topo. Só aceita o campo no início da linha (com dobra RFC 5322):
   * "message-id:" dentro de listas {@code h=} de DKIM/ARC não conta.
   */
  public static String extractMessageId(String raw) {
    if (raw == null) {
      return null;
    }
    return normalizeMessageId(headerValue(topLevelHeaderBlock(raw), "Message-ID"));
  }

  static String normalizeMessageId(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String compact = value.replaceAll("\\s+", "");
    Matcher angle = MESSAGE_ID_ANGLE.matcher(compact);
    String id = angle.find() ? angle.group(1) : compact.replaceAll("^<|>$", "");
    return MESSAGE_ID_ADDR.matcher(id).matches() ? "<" + id + ">" : null;
  }

  /** Message-ID sintético para .eml de lab sem header (reply file outbox). */
  public static String labSyntheticMessageId(String emailUuid) {
    if (emailUuid == null || emailUuid.isBlank()) {
      return null;
    }
    return "<" + emailUuid.trim() + "@lab.inbound>";
  }
}