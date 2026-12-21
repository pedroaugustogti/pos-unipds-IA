package com.acme.lab.inbox.support;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Paridade {@code apps/inbox-pipeline/src/domain/classify.mjs} + metadados no {@code content_extract}. */
public final class EmlTextExtractor {

  private static final Pattern PLAIN_PART =
      Pattern.compile(
          "Content-Type:\\s*text/plain[\\s\\S]*?\\n\\n([\\s\\S]*?)(?=\\n--|\\nContent-Type:|$)",
          Pattern.CASE_INSENSITIVE);
  private static final Pattern QP_ENCODING =
      Pattern.compile("Content-Transfer-Encoding:\\s*quoted-printable", Pattern.CASE_INSENSITIVE);
  private static final Pattern QP_SOFT = Pattern.compile("=\\r?\\n");
  private static final Pattern QP_HEX = Pattern.compile("=([0-9A-Fa-f]{2})");
  private static final Pattern SIGNATURE_NAME = Pattern.compile("(?m)^\\*\\s*(.+?)\\s*\\*$");

  private EmlTextExtractor() {}

  /** Corpo legível (sem headers SMTP / multipart cru). */
  public static String extractBody(String rawMime) {
    if (rawMime == null || rawMime.isBlank()) {
      return "";
    }
    String s = rawMime.replace("\r\n", "\n");

    Matcher plain = PLAIN_PART.matcher(s);
    String body;
    if (plain.find()) {
      body = plain.group(1);
    } else {
      String[] parts = s.split("\n\n", -1);
      if (parts.length > 1) {
        body =
            java.util.Arrays.stream(parts, 1, parts.length)
                .filter(p -> !p.matches("(?is)^Received:.*"))
                .filter(p -> !p.matches("(?is)^ARC-.*"))
                .max(java.util.Comparator.comparingInt(String::length))
                .orElse(parts[parts.length - 1]);
      } else {
        body = s;
      }
    }

    if (QP_ENCODING.matcher(s).find() || QP_SOFT.matcher(body).find() || QP_HEX.matcher(body).find()) {
      body = decodeQuotedPrintable(body);
    }

    body = htmlToPlainIfNeeded(body);
    body = body.replaceAll("[ \\t]+", " ").replaceAll(" ?\n ?", "\n").trim();
    if (body.length() > 50_000) {
      body = body.substring(0, 50_000) + "…";
    }
    return body;
  }

  /**
   * Metadados para triage: nome, e-mail, pedidos (subject + body). {@code content} guarda só o body.
   */
  public static String buildContentExtract(String rawMime) {
    String subject = InboundEmailHeaders.extractSubject(rawMime);
    if (subject == null || subject.isBlank()) {
      subject = "";
    }
    String fromEmail = InboundEmailHeaders.extractFromAddress(rawMime);
    String body = extractBody(rawMime);
    String customerName = resolveCustomerName(rawMime, body);

    Set<String> orderIds = new LinkedHashSet<>();
    for (String id : InboundOrderIdExtractor.extractAll(subject)) {
      orderIds.add(id);
    }
    for (String id : InboundOrderIdExtractor.extractAll(body)) {
      orderIds.add(id);
    }

    StringBuilder sb = new StringBuilder();
    appendLine(sb, "customer_name", customerName);
    appendLine(sb, "from_email", fromEmail);
    appendLine(sb, "order_ids", orderIds.isEmpty() ? null : String.join(", ", orderIds));
    if (!subject.isBlank()) {
      appendLine(sb, "subject", subject);
    }
    return sb.toString().trim();
  }

  /** Legado: subject + body (triage quando {@code content_extract} vazio). */
  public static String extractReadable(String rawMime) {
    String subject = InboundEmailHeaders.extractSubject(rawMime);
    String body = extractBody(rawMime);
    if (subject == null || subject.isBlank()) {
      return body;
    }
    if (body.isBlank()) {
      return subject;
    }
    return subject + "\n\n" + body;
  }

  private static String resolveCustomerName(String rawMime, String body) {
    String fromName = InboundEmailHeaders.extractFromDisplayName(rawMime);
    if (fromName != null && !fromName.isBlank()) {
      return fromName;
    }
    Matcher sig = SIGNATURE_NAME.matcher(body != null ? body : "");
    String last = null;
    while (sig.find()) {
      last = sig.group(1).trim();
    }
    return last != null ? last : "";
  }

  private static void appendLine(StringBuilder sb, String key, String value) {
    if (value == null || value.isBlank()) {
      return;
    }
    if (!sb.isEmpty()) {
      sb.append('\n');
    }
    sb.append(key).append(": ").append(value.trim());
  }

  private static String decodeQuotedPrintable(String body) {
    String normalized = QP_SOFT.matcher(body).replaceAll("");
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    Matcher hex = QP_HEX.matcher(normalized);
    int pos = 0;
    while (hex.find()) {
      appendLatin1Bytes(bytes, normalized.substring(pos, hex.start()));
      bytes.write(Integer.parseInt(hex.group(1), 16));
      pos = hex.end();
    }
    appendLatin1Bytes(bytes, normalized.substring(pos));
    return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
  }

  private static void appendLatin1Bytes(ByteArrayOutputStream bytes, String chunk) {
    for (int i = 0; i < chunk.length(); i++) {
      bytes.write((byte) chunk.charAt(i));
    }
  }

  private static String htmlToPlainIfNeeded(String body) {
    if (body == null || !body.contains("<")) {
      return body != null ? body : "";
    }
    return body
        .replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ")
        .replaceAll("(?is)<br\\s*/?>", "\n")
        .replaceAll("(?is)</(p|div|li|tr)>", "\n")
        .replaceAll("<[^>]+>", " ");
  }
}