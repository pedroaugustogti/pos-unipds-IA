package com.acme.ecommerce.mcp.email.typed.shared;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.common.delivery.EmailDeliveryGateway;
import com.acme.ecommerce.mcp.email.common.delivery.EmailDeliveryRequest;
import com.acme.ecommerce.mcp.email.common.delivery.EmailDeliveryResult;
import org.springframework.stereotype.Component;

/**
 * Conexão singleton de envio, compartilhada por todos os tipos de template. Usa a configuração
 * atual do Cloudflare (com fallback para arquivo na outbox) pelo gateway existente.
 */
@Component
@LabSingletonBean
public class EmailTransportConnection {

  private final EmailDeliveryGateway gateway;

  public EmailTransportConnection(EmailDeliveryGateway gateway) {
    this.gateway = gateway;
  }

  public EmailDeliveryResult deliver(EmailDeliveryRequest request) throws Exception {
    return gateway.deliver(request);
  }
}
