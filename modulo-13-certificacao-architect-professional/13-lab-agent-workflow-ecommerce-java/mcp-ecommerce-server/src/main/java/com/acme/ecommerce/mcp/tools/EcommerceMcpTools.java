package com.acme.ecommerce.mcp.tools;

import com.acme.ecommerce.mcp.domain.EvershopOrderService;
import com.acme.ecommerce.mcp.domain.EvershopOrderService.ToolFailure;
import com.acme.ecommerce.mcp.email.SendEmailService;
import com.acme.ecommerce.mcp.support.PiiUtils;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

/** Nomes e contratos alinhados ao lab 11 {@code mcp/ecommerce-server.mjs}. */
@Component
public class EcommerceMcpTools {

  private static final Logger log = LoggerFactory.getLogger(EcommerceMcpTools.class);

  private final EvershopOrderService orders;
  private final SendEmailService sendEmailService;

  public EcommerceMcpTools(EvershopOrderService orders, SendEmailService sendEmailService) {
    this.orders = orders;
    this.sendEmailService = sendEmailService;
  }

  @Tool(
      name = "lookup_customer",
      description =
          "Dados de cadastro do próprio solicitante (From), mascarados. Somente leitura.")
  public Map<String, Object> lookupCustomer(String claimant_email, String customer_id) {
    return orders.lookupCustomer(claimant_email, customer_id);
  }

  @Tool(
      name = "lookup_order",
      description = "Pedido, total e status. Exige claimant_email (From). Somente leitura.")
  public Map<String, Object> lookupOrder(String order_id, String claimant_email) {
    return orders.lookupOrder(order_id, claimant_email);
  }

  @Tool(
      name = "verify_payment",
      description =
          "Status do pagamento (capturado, reembolsado, falhou). Exige claimant_email (From). Somente leitura.")
  public Map<String, Object> verifyPayment(String order_id, String claimant_email) {
    return orders.verifyPayment(order_id, claimant_email);
  }

  @Tool(
      name = "process_refund",
      description =
          "Reembolsa o pedido (idempotente). Só após verify_payment confirmar pagamento capturado. Acima do limiar auto exige aprovação humana (hitl_required).")
  public Map<String, Object> processRefund(
      String order_id,
      String claimant_email,
      long amount_cents,
      String currency,
      String reason_id,
      String idempotency_key) {
    return orders.processRefund(
        order_id, claimant_email, amount_cents, currency, reason_id, idempotency_key);
  }

  @Tool(
      name = "redact_pii",
      description =
          "Mascara/redige PII em texto. Use antes de drafts ao cliente. mode=mask (default) | redact.")
  public Map<String, Object> redactPii(String text, String mode) {
    if (text == null || text.isBlank()) {
      throw new ToolFailure("Informe text");
    }
    String m = "redact".equals(mode) ? "redact" : "mask";
    Map<String, Object> out = new HashMap<>(PiiUtils.redactText(text, m));
    log.info("redact_pii mode={} total={}", m, out.get("total"));
    return out;
  }

  @Tool(
      name = "report_delivery_delay",
      description = "Registra atraso de entrega (lab). Fase 4: persistência inbox.")
  public Map<String, Object> reportDeliveryDelay(
      String order_id, String claimant_email, String notes) {
    Map<String, Object> out = new HashMap<>();
    out.put("ok", true);
    out.put("order_id", order_id);
    out.put("case_id", "LAB-DELAY-" + order_id);
    out.put("status", "recorded");
    out.put("notes", notes != null ? notes : "");
    log.info("report_delivery_delay order_id={}", order_id);
    return out;
  }

  @Tool(
      name = "report_product_issue",
      description = "Registra problema de produto (lab). Fase 4: persistência inbox.")
  public Map<String, Object> reportProductIssue(
      String order_id, String claimant_email, String issue_type, String notes) {
    Map<String, Object> out = new HashMap<>();
    out.put("ok", true);
    out.put("order_id", order_id);
    out.put("case_id", "LAB-ISSUE-" + order_id);
    out.put("issue_type", issue_type != null ? issue_type : "other");
    out.put("status", "recorded");
    log.info("report_product_issue order_id={} type={}", order_id, issue_type);
    return out;
  }

  @Tool(
      name = "send_email",
      description =
          "E-mail HTML via templates lab 11. Suporte: support-* + email_id (reply). template_vars JSON. Idempotente.")
  public Map<String, Object> sendEmail(
      String to,
      String template,
      String template_vars,
      String subject,
      String body,
      String email_id,
      String in_reply_to,
      String idempotency_key) {
    Map<String, Object> result =
        sendEmailService.send(
            new SendEmailService.SendEmailRequest(
                to, template, template_vars, subject, body, email_id, in_reply_to, idempotency_key));
    log.info(
        "send_email to={} template={} ok={}",
        to,
        template,
        result.get("ok"));
    return result;
  }

  @Tool(
      name = "extract_email",
      description = "Extrai metadados de arquivo .eml (lab). Preferir skill email-intake no runner.")
  public Map<String, Object> extractEmail(String eml_path) {
    throw new ToolFailure("extract_email ainda não portado no MCP Java");
  }
}