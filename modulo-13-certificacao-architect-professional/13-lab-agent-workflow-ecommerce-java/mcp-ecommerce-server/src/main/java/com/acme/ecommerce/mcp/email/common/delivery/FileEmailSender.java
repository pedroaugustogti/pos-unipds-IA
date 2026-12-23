package com.acme.ecommerce.mcp.email.common.delivery;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
@LabSingletonBean
public class FileEmailSender {

  public Delivery send(
      Path outboxDir,
      String from,
      String to,
      String subject,
      String text,
      Map<String, String> extraHeaders)
      throws IOException {
    Files.createDirectories(outboxDir);
    String id =
        "out-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);
    StringBuilder headers = new StringBuilder();
    headers.append("From: ").append(from).append("\r\n");
    headers.append("To: ").append(to).append("\r\n");
    headers.append("Subject: ").append(subject).append("\r\n");
    headers.append("Date: ").append(Instant.now()).append("\r\n");
    headers.append("Message-ID: <").append(id).append("@lab.local>\r\n");
    headers.append("MIME-Version: 1.0\r\n");
    headers.append("Content-Type: text/plain; charset=UTF-8\r\n");
    if (extraHeaders != null) {
      for (var e : extraHeaders.entrySet()) {
        headers.append(e.getKey()).append(": ").append(e.getValue()).append("\r\n");
      }
    }
    headers.append("\r\n").append(text);
    Path eml = outboxDir.resolve(id + ".eml");
    Files.writeString(eml, headers.toString());
    return new Delivery("file", id, eml.toString());
  }

  public record Delivery(String provider, String messageId, String path) {}
}