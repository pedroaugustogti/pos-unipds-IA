package com.acme.ecommerce.mcp.email.typed.shared;

import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utilitária compartilhada: mescla os parâmetros de um DTO com um template em String e devolve o
 * HTML (ou o assunto) pronto para envio.
 */
public final class EmailTemplateUtil {

  private static final Pattern RAW = Pattern.compile("\\{\\{\\{\\s*([a-zA-Z0-9_.-]+)\\s*\\}\\}\\}");
  private static final Pattern ESCAPED = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_.-]+)\\s*\\}\\}");

  private EmailTemplateUtil() {}

  /**
   * Substitui {{param}} (com escape quando {@code html} for true) e {{{param}}} (sem escape).
   */
  public static String render(String template, EmailTemplateParams params, boolean html) {
    Map<String, String> escaped = params.placeholders();
    Map<String, String> raw = params.rawPlaceholders();
    String withRaw =
        replace(RAW, template, key -> raw.getOrDefault(key, escaped.getOrDefault(key, "")));
    return replace(
        ESCAPED,
        withRaw,
        key -> {
          String value = escaped.getOrDefault(key, "");
          return html ? escapeHtml(value) : value;
        });
  }

  /** Lê um valor de um mapa de origem como String (vazio quando ausente). */
  public static String text(Map<String, ?> data, String key) {
    Object value = data == null ? null : data.get(key);
    return value == null ? "" : String.valueOf(value);
  }

  /** Converte o HTML em texto simples para a parte text/plain do e-mail. */
  public static String toText(String html) {
    return html.replaceAll("<head[\\s\\S]*?</head>", " ")
        .replaceAll("<style[\\s\\S]*?</style>", " ")
        .replaceAll("<br\\s*/?>", "\n")
        .replaceAll("</p>", "\n\n")
        .replaceAll("<[^>]+>", " ")
        .replaceAll("\\s{2,}", " ")
        .trim();
  }

  private static String replace(Pattern pattern, String source, Function<String, String> value) {
    Matcher matcher = pattern.matcher(source);
    StringBuilder sb = new StringBuilder();
    while (matcher.find()) {
      matcher.appendReplacement(sb, Matcher.quoteReplacement(value.apply(matcher.group(1))));
    }
    matcher.appendTail(sb);
    return sb.toString();
  }

  private static String escapeHtml(String value) {
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;");
  }
}
