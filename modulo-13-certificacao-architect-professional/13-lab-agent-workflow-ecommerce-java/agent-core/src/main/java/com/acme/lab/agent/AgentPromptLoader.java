package com.acme.lab.agent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class AgentPromptLoader {

  public String load(String classpathLocation) throws IOException {
    String raw =
        new ClassPathResource(classpathLocation).getContentAsString(StandardCharsets.UTF_8);
    return stripFrontmatter(raw);
  }

  private static String stripFrontmatter(String raw) {
    if (!raw.startsWith("---")) {
      return raw.trim();
    }
    int end = raw.indexOf("---", 3);
    if (end < 0) {
      return raw.trim();
    }
    return raw.substring(end + 3).trim();
  }
}