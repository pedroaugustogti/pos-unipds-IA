package com.acme.ecommerce.mcp.delivery.email;

import com.acme.ecommerce.mcp.delivery.dto.ShipmentDeliveredEmailParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Serviço do template SHIPMENT_DELIVERED: compõe assunto, texto e HTML a partir dos parâmetros. */
@Service
public class ShipmentDeliveredEmailService implements TypedEmailTemplate {

  private final ShipmentDeliveredEmailHelper helper;

  public ShipmentDeliveredEmailService(ShipmentDeliveredEmailHelper helper) {
    this.helper = helper;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.SHIPMENT_DELIVERED;
  }

  @Override
  public List<String> requiredVars() {
    return List.of();
  }

  @Override
  public EmailTemplateStrategy strategy(Map<String, ?> vars) {
    return helper.strategy(helper.populate(vars));
  }

  @Override
  public String renderHtml(EmailTemplateParams params) {
    return helper.merge(params);
  }
}
