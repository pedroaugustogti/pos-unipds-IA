package com.acme.ecommerce.mcp.email.typed.shared;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.io.ClassPathResource;

/** Utilitária que obtém o HTML do template do classpath ({@code templates/email/}) como String. */
public final class EmailTemplateLoader {

  private static final String BASE = "templates/email/";
  private static final Map<EmailTemplateType, String> CACHE = new ConcurrentHashMap<>();

  private EmailTemplateLoader() {}

  public static String load(EmailTemplateType type) {
    return CACHE.computeIfAbsent(type, EmailTemplateLoader::read);
  }

  private static String read(EmailTemplateType type) {
    ClassPathResource resource = new ClassPathResource(BASE + type.relativePath());
    try (InputStream in = resource.getInputStream()) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new IllegalStateException("template não encontrado: " + BASE + type.relativePath(), e);
    }
  }
}
