package com.acme.ecommerce.mcp.email.common.template;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class EmailTemplateRendererTest {

  @Test
  void placeholdersEscapeAndRaw() {
    String html = "<p>{{name}} {{{raw}}}</p>";
    String out =
        EmailTemplateRenderer.applyPlaceholders(
            html, Map.of("name", "a<b>", "raw", "<strong>x</strong>"));
    assertEquals("<p>a&lt;b&gt; <strong>x</strong></p>", out);
  }
}