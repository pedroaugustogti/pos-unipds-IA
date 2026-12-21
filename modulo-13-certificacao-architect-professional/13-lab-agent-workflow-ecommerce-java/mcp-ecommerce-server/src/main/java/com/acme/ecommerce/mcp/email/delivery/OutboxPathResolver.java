package com.acme.ecommerce.mcp.email.delivery;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.support.EmailSendConstants;
import java.nio.file.Path;
import org.springframework.stereotype.Component;

@Component
@LabSingletonBean
public class OutboxPathResolver {

  private final AcmeMcpProperties properties;

  public OutboxPathResolver(AcmeMcpProperties properties) {
    this.properties = properties;
  }

  public Path resolve() {
    String configured = properties.emailOutboxDir();
    if (configured != null && !configured.isBlank()) {
      return Path.of(configured);
    }
    return Path.of(
        System.getProperty("java.io.tmpdir"), EmailSendConstants.DEFAULT_OUTBOX_DIR_NAME);
  }
}