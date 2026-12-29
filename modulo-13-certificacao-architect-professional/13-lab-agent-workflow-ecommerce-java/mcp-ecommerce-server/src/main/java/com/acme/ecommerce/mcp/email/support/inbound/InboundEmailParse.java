package com.acme.ecommerce.mcp.email.support.inbound;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class InboundEmailParse {

  private static final Pattern FROM_ANGLE =
      Pattern.compile("From:\\s*[^<\\n]*<([^>\\s]+@[^>\\s]+)>", Pattern.CASE_INSENSITIVE);
  private static final Pattern FROM_BARE =
      Pattern.compile("From:\\s*([^\\s<]+@[^\\s>]+)", Pattern.CASE_INSENSITIVE);
  private static final Pattern SUBJECT = Pattern.compile("Subject:\\s*(.+)$", Pattern.MULTILINE);
  private static final Pattern MESSAGE_ID_ANGLE = Pattern.compile("<([^<>]+)>");
  private static final Pattern MESSAGE_ID_ADDR = Pattern.compile("[^<>@\\s]+@[^<>@\\s]+");

  private InboundEmailParse() {}

  static String extractFromAddress(String raw) {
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

  static String extractSubject(String raw) {
    if (raw == null) {
      return null;
    }
    Matcher m = SUBJECT.matcher(raw);
    return m.find() ? m.group(1).trim() : null;
  }

  /**
   * Message-ID do cabeçalho de topo, só no início da linha (com dobra RFC 5322). "message-id:"
   * dentro de listas {@code h=} de DKIM/ARC não conta.
   */
  static String extractMessageId(String raw) {
    if (raw == null) {
      return null;
    }
    String value = topLevelHeader(raw, "message-id");
    if (value == null || value.isBlank()) {
      return null;
    }
    String compact = value.replaceAll("\\s+", "");
    Matcher angle = MESSAGE_ID_ANGLE.matcher(compact);
    String id = angle.find() ? angle.group(1) : compact.replaceAll("^<|>$", "");
    return MESSAGE_ID_ADDR.matcher(id).matches() ? "<" + id + ">" : null;
  }

  private static String topLevelHeader(String raw, String lowerName) {
    String s = raw.replace("\r\n", "\n");
    int sep = s.indexOf("\n\n");
    String block = sep >= 0 ? s.substring(0, sep) : s;
    StringBuilder value = null;
    for (String line : block.split("\n")) {
      boolean folded = line.startsWith(" ") || line.startsWith("\t");
      if (value != null) {
        if (!folded) {
          break;
        }
        value.append(line.strip());
        continue;
      }
      int colon = line.indexOf(':');
      if (!folded && colon > 0 && line.substring(0, colon).trim().equalsIgnoreCase(lowerName)) {
        value = new StringBuilder(line.substring(colon + 1).strip());
      }
    }
    return value != null ? value.toString() : null;
  }
}