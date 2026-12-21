package com.acme.ecommerce.mcp.email.template;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.config.LabSingletonBean;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Component
@LabSingletonBean
public class EmailTemplateRenderer {

  private static final Set<String> TEMPLATES =
      Set.of(
          "purchase-confirmation",
          "shipment-shipped",
          "shipment-delivered",
          "shipment-canceled",
          "payment-identified",
          "payment-refunded",
          "support-refund",
          "support-delivery",
          "support-payment");

  private final AcmeMcpProperties properties;
  private final JsonMapper jsonMapper;
  private Map<String, String> subjectsCache;

  public EmailTemplateRenderer(AcmeMcpProperties properties, JsonMapper jsonMapper) {
    this.properties = properties;
    this.jsonMapper = jsonMapper;
  }

  public boolean isKnownTemplate(String name) {
    return name != null && TEMPLATES.contains(name.trim());
  }

  public Rendered render(String template, Map<String, Object> vars) throws IOException {
    String id = template.trim();
    if (!TEMPLATES.contains(id)) {
      throw new IllegalArgumentException("template inválido: " + id);
    }
    Path root = Path.of(properties.nodeLabRoot(), "templates", "email");
    String htmlRaw = Files.readString(root.resolve("html").resolve(id + ".html"));
    Map<String, Object> data = vars != null ? vars : Map.of();
    String html = applyPlaceholders(htmlRaw, data);
    String subjectTpl = loadSubjects(root).getOrDefault(id, "");
    String subject = applyPlaceholders(subjectTpl, data);
    return new Rendered(id, subject, html, htmlToText(html));
  }

  private Map<String, String> loadSubjects(Path root) throws IOException {
    if (subjectsCache == null) {
      subjectsCache =
          jsonMapper.readValue(
              Files.readString(root.resolve("subjects.json")),
              new TypeReference<>() {});
    }
    return subjectsCache;
  }

  static String applyPlaceholders(String source, Map<String, Object> data) {
    String out = source;
    var triple = java.util.regex.Pattern.compile("\\{\\{\\{\\s*([a-zA-Z0-9_.-]+)\\s*\\}\\}\\}");
    var single = java.util.regex.Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_.-]+)\\s*\\}\\}");
    var tripleMatcher = triple.matcher(out);
    StringBuffer sb = new StringBuffer();
    while (tripleMatcher.find()) {
      String key = tripleMatcher.group(1);
      String val = data.containsKey(key) ? String.valueOf(data.get(key)) : "";
      tripleMatcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(val));
    }
    tripleMatcher.appendTail(sb);
    out = sb.toString();
    sb = new StringBuffer();
    var singleMatcher = single.matcher(out);
    while (singleMatcher.find()) {
      String key = singleMatcher.group(1);
      String val = data.containsKey(key) ? escapeHtml(String.valueOf(data.get(key))) : "";
      singleMatcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(val));
    }
    singleMatcher.appendTail(sb);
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

  static String htmlToText(String html) {
    return html
        .replaceAll("<head[\\s\\S]*?</head>", " ")
        .replaceAll("<style[\\s\\S]*?</style>", " ")
        .replaceAll("<br\\s*/?>", "\n")
        .replaceAll("</p>", "\n\n")
        .replaceAll("<[^>]+>", " ")
        .replaceAll("\\s{2,}", " ")
        .trim();
  }

  public record Rendered(String template, String subject, String html, String text) {}
}