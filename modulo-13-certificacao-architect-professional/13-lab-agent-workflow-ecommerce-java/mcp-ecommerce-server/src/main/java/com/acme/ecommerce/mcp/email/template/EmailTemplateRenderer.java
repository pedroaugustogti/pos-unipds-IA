package com.acme.ecommerce.mcp.email.template;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.config.LabSingletonBean;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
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
  private final ResourceLoader resourceLoader;
  private final JsonMapper jsonMapper;
  private Map<String, String> subjectsCache;

  public EmailTemplateRenderer(
      AcmeMcpProperties properties, ResourceLoader resourceLoader, JsonMapper jsonMapper) {
    this.properties = properties;
    this.resourceLoader = resourceLoader;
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
    String htmlRaw = readUtf8(templateResource("html/" + id + ".html"));
    Map<String, Object> data = vars != null ? vars : Map.of();
    String html = applyPlaceholders(htmlRaw, data);
    String subjectTpl = loadSubjects().getOrDefault(id, "");
    String subject = applyPlaceholders(subjectTpl, data);
    return new Rendered(id, subject, html, htmlToText(html));
  }

  private Resource templateResource(String relative) {
    String base = properties.emailTemplatesLocation();
    if (!base.endsWith("/")) {
      base = base + "/";
    }
    Resource r = resourceLoader.getResource(base + relative);
    if (!r.exists()) {
      throw new IllegalStateException("template não encontrado: " + base + relative);
    }
    return r;
  }

  private String readUtf8(Resource resource) throws IOException {
    return StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
  }

  private Map<String, String> loadSubjects() throws IOException {
    if (subjectsCache == null) {
      subjectsCache =
          jsonMapper.readValue(
              readUtf8(templateResource("subjects.json")), new TypeReference<>() {});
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