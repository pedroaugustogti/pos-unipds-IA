package com.acme.ecommerce.mcp.tools;

import com.acme.ecommerce.mcp.delivery.service.DeliveryReportService;
import com.acme.ecommerce.mcp.email.common.application.SendEmailCommand;
import com.acme.ecommerce.mcp.email.common.application.SendEmailService;
import com.acme.ecommerce.mcp.payments.service.PaymentVerificationService;
import com.acme.ecommerce.mcp.purchase.service.PurchaseOrderService;
import com.acme.ecommerce.mcp.refund.service.RefundService;
import com.acme.ecommerce.mcp.support.PiiUtils;
import com.acme.ecommerce.mcp.support.ToolFailure;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/** Tools MCP ecommerce (contrato estável do lab). */
@Component
public class EcommerceMcpTools {

  private static final Logger log = LoggerFactory.getLogger(EcommerceMcpTools.class);

  private final PurchaseOrderService purchase;
  private final PaymentVerificationService payments;
  private final RefundService refunds;
  private final DeliveryReportService delivery;
  private final SendEmailService sendEmailService;

  public EcommerceMcpTools(
      PurchaseOrderService purchase,
      PaymentVerificationService payments,
      RefundService refunds,
      DeliveryReportService delivery,
      SendEmailService sendEmailService) {
    this.purchase = purchase;
    this.payments = payments;
    this.refunds = refunds;
    this.delivery = delivery;
    this.sendEmailService = sendEmailService;
  }

  @McpTool(
      name = "lookup_customer",
      description =
          "Dados de cadastro do próprio solicitante (From), mascarados. Somente leitura.")
  public Map<String, Object> lookupCustomer(
      @McpToolParam(description = "E-mail do solicitante (From do ticket)", required = true)
          String claimant_email,
      @McpToolParam(description = "ID do cliente no evershop", required = true) String customer_id) {
    return purchase.lookupCustomer(claimant_email, customer_id);
  }

  @McpTool(
      name = "lookup_order",
      description = "Pedido, total e status. Exige claimant_email (From). Somente leitura.")
  public Map<String, Object> lookupOrder(
      @McpToolParam(description = "Número/ID do pedido", required = true) String order_id,
      @McpToolParam(description = "E-mail do solicitante (From)", required = true)
          String claimant_email) {
    return purchase.lookupOrder(order_id, claimant_email);
  }

  @McpTool(
      name = "verify_payment",
      description =
          "Status do pagamento (capturado, reembolsado, falhou). Exige claimant_email (From). Somente leitura.")
  public Map<String, Object> verifyPayment(
      @McpToolParam(description = "Número/ID do pedido", required = true) String order_id,
      @McpToolParam(description = "E-mail do solicitante (From)", required = true)
          String claimant_email) {
    return payments.verifyPayment(order_id, claimant_email);
  }

  @McpTool(
      name = "process_refund",
      description =
          "Reembolsa o pedido (idempotente). Só após verify_payment confirmar pagamento capturado. Acima do limiar auto exige aprovação humana (hitl_required).")
  public Map<String, Object> processRefund(
      @McpToolParam(description = "Número/ID do pedido", required = true) String order_id,
      @McpToolParam(description = "E-mail do solicitante (From)", required = true)
          String claimant_email,
      @McpToolParam(description = "Valor em centavos", required = true) long amount_cents,
      @McpToolParam(description = "Moeda (ex. BRL)", required = true) String currency,
      @McpToolParam(description = "Motivo padronizado (reason_id)", required = true)
          String reason_id,
      @McpToolParam(description = "Chave de idempotência", required = true)
          String idempotency_key,
      @McpToolParam(
              description =
                  "Resumo em 1 frase, PT-BR, do motivo do cliente com base no histórico de e-mails do caso. Sem dados pessoais completos. Mostrado ao aprovador.",
              required = false)
          String reason_summary,
      @McpToolParam(
              description =
                  "email_id do e-mail de suporte que originou o caso (EMAIL_ID do contexto). Liga a aprovação ao e-mail para fechar o caso depois do reembolso.",
              required = false)
          String email_id) {
    return refunds.processRefund(
        order_id,
        claimant_email,
        amount_cents,
        currency,
        reason_id,
        reason_summary,
        parseEmailId(email_id),
        idempotency_key);
  }

  /** email_id vazio vira null; formato inválido é erro (não ignora o vínculo com o e-mail). */
  static java.util.UUID parseEmailId(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return java.util.UUID.fromString(raw.strip());
    } catch (IllegalArgumentException e) {
      throw new com.acme.ecommerce.mcp.support.ToolFailure("email_id inválido: " + raw);
    }
  }

  @McpTool(
      name = "redact_pii",
      description =
          "Mascara/redige PII em texto. Use antes de drafts ao cliente. mode=mask (default) | redact.")
  public Map<String, Object> redactPii(
      @McpToolParam(description = "Texto com possível PII", required = true) String text,
      @McpToolParam(description = "mask (default) ou redact", required = false) String mode) {
    if (text == null || text.isBlank()) {
      throw new ToolFailure("Informe text");
    }
    String m = "redact".equals(mode) ? "redact" : "mask";
    Map<String, Object> out = new HashMap<>(PiiUtils.redactText(text, m));
    log.info("redact_pii mode={} total={}", m, out.get("total"));
    return out;
  }

  @McpTool(
      name = "report_delivery_delay",
      description = "Registra atraso de entrega (lab). Fase 4: persistência inbox.")
  public Map<String, Object> reportDeliveryDelay(
      @McpToolParam(description = "Número/ID do pedido", required = true) String order_id,
      @McpToolParam(description = "E-mail do solicitante (From)", required = true)
          String claimant_email,
      @McpToolParam(description = "Observações", required = false) String notes) {
    return delivery.recordDelay(order_id, claimant_email, notes);
  }

  @McpTool(
      name = "report_product_issue",
      description = "Registra problema de produto (lab). Fase 4: persistência inbox.")
  public Map<String, Object> reportProductIssue(
      @McpToolParam(description = "Número/ID do pedido", required = true) String order_id,
      @McpToolParam(description = "E-mail do solicitante (From)", required = true)
          String claimant_email,
      @McpToolParam(description = "Tipo do problema", required = false) String issue_type,
      @McpToolParam(description = "Observações", required = false) String notes) {
    Map<String, Object> out = new HashMap<>();
    out.put("ok", true);
    out.put("order_id", order_id);
    out.put("case_id", "LAB-ISSUE-" + order_id);
    out.put("issue_type", issue_type != null ? issue_type : "other");
    out.put("status", "recorded");
    log.info("report_product_issue order_id={} type={}", order_id, issue_type);
    return out;
  }

  @McpTool(
      name = "send_email",
      description =
          "E-mail HTML via classpath templates/email. Suporte: support-* + email_id (reply). template_vars JSON. Idempotente.")
  public Map<String, Object> sendEmail(
      @McpToolParam(description = "Destinatário", required = true) String to,
      @McpToolParam(description = "Nome do template (classpath templates/email)", required = true) String template,
      @McpToolParam(description = "Variáveis do template (JSON)", required = false)
          String template_vars,
      @McpToolParam(description = "Assunto (override)", required = false) String subject,
      @McpToolParam(description = "Corpo HTML (override)", required = false) String body,
      @McpToolParam(description = "ID do e-mail inbox (reply)", required = false) String email_id,
      @McpToolParam(description = "Message-ID In-Reply-To", required = false) String in_reply_to,
      @McpToolParam(description = "Chave de idempotência", required = true)
          String idempotency_key) {
    return sendEmailService.send(
        new SendEmailCommand(
            to, template, template_vars, subject, body, email_id, in_reply_to, idempotency_key));
  }

  @McpTool(
      name = "extract_email",
      description = "Extrai metadados de arquivo .eml (lab). Preferir skill email-intake no runner.")
  public Map<String, Object> extractEmail(
      @McpToolParam(description = "Caminho do arquivo .eml", required = true) String eml_path) {
    throw new ToolFailure("extract_email ainda não portado no MCP Java");
  }
}