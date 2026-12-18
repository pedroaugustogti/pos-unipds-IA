package com.acme.ecommerce.mcp.email;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class SendEmailService {

  private static final Set<String> REPLY_TEMPLATES =
      Set.of("support-refund", "support-delivery", "support-payment");

  private static final Map<String, List<String>> REQUIRED_VARS =
      Map.of(
          "support-refund",
          List.of(
              "refund_status",
              "refund_amount",
              "refund_reason",
              "case_id",
              "order_number"),
          "support-delivery", List.of("case_id", "order_number"),
          "support-payment",
          List.of("payment_status", "payment_amount", "case_id", "order_number"));

  private final AcmeMcpProperties properties;
  private final EmailTemplateRenderer templateRenderer;
  private final FileEmailSender fileEmailSender;
  private final EmailSendIdempotencyStore idempotencyStore;
  private final JdbcTemplate inboxJdbc;
  private final ObjectMapper objectMapper;

  public SendEmailService(
      AcmeMcpProperties properties,
      EmailTemplateRenderer templateRenderer,
      FileEmailSender fileEmailSender,
      EmailSendIdempotencyStore idempotencyStore,
      @Qualifier("inbox") JdbcTemplate inboxJdbc,
      ObjectMapper objectMapper) {
    this.properties = properties;
    this.templateRenderer = templateRenderer;
    this.fileEmailSender = fileEmailSender;
    this.idempotencyStore = idempotencyStore;
    this.inboxJdbc = inboxJdbc;
    this.objectMapper = objectMapper;
  }

  public Map<String, Object> send(SendEmailRequest req) {
    try {
      if (properties.emailFrom() == null || properties.emailFrom().isBlank()) {
        return error("acme.mcp.email-from obrigatório");
      }
      if (req.to() == null || req.to().isBlank()) {
        return error("to é obrigatório");
      }

      ResolvedContent content = resolveContent(req);
      if (content.error() != null) {
        return error(content.error());
      }

      String emailId = req.emailId();
      String to = req.to().toLowerCase();
      String subject = content.subject();
      String body = content.body();
      String template = content.template();
      String inReplyTo = req.inReplyTo();

      if (template != null && REPLY_TEMPLATES.contains(template)) {
        if (emailId == null || emailId.isBlank()) {
          return error("send_email (suporte) exige email_id do inbound");
        }
        InboundRow inbound = loadInbound(emailId);
        if (inbound == null) {
          return error("inbound email_id não encontrado: " + emailId);
        }
        String inboundFrom = InboundEmailParse.extractFromAddress(inbound.content());
        String inboundMsgId = InboundEmailParse.extractMessageId(inbound.content());
        String inboundSubject = InboundEmailParse.extractSubject(inbound.content());
        if (inboundMsgId == null) {
          return error(
              "inbound sem Message-ID — impossível responder (In-Reply-To)");
        }
        if (inboundFrom != null && !to.equalsIgnoreCase(inboundFrom)) {
          return error("to deve ser o From do inbound (" + inboundFrom + ")");
        }
        inReplyTo = inReplyTo != null ? inReplyTo : inboundMsgId;
        subject = replySubject(inboundSubject);
        to = inboundFrom != null ? inboundFrom : to;
      }

      String key =
          req.idempotencyKey() != null && !req.idempotencyKey().isBlank()
              ? req.idempotencyKey()
              : sendKey(to, subject, body, emailId, template);
      var existing = idempotencyStore.load(key);
      if (existing.isPresent()) {
        Map<String, Object> replay = new HashMap<>(existing.get());
        replay.put("replayed", true);
        replay.put("idempotency_key", key);
        return ok(replay);
      }

      Map<String, String> headers = new LinkedHashMap<>();
      if (inReplyTo != null) {
        headers.put("In-Reply-To", inReplyTo);
        headers.put("References", inReplyTo);
      }
      if (emailId != null) {
        headers.put("X-Lab-Email-Id", emailId);
      }
      if (template != null) {
        headers.put("X-Lab-Email-Template", template);
      }

      Path outbox = resolveOutbox();
      FileEmailSender.Delivery delivery =
          fileEmailSender.send(outbox, properties.emailFrom(), to, subject, body, headers);

      UUID replyId = null;
      if (emailId != null) {
        replyId =
            inboxJdbc.queryForObject(
                "INSERT INTO email_replies (email_id, content) VALUES (?::uuid, ?) RETURNING id",
                (rs, rowNum) -> UUID.fromString(rs.getString("id")),
                emailId,
                body);
      }

      Map<String, Object> result = new LinkedHashMap<>();
      result.put("ok", true);
      result.put("status", "queued_local");
      result.put("provider", delivery.provider());
      result.put("from", properties.emailFrom());
      result.put("to", to);
      result.put("subject", subject);
      result.put("template", template);
      result.put("email_id", emailId);
      result.put("in_reply_to", inReplyTo);
      result.put("message_id", delivery.messageId());
      result.put("outbox_path", delivery.path());
      result.put("reply_id", replyId != null ? replyId.toString() : null);
      result.put("idempotency_key", key);
      result.put("replayed", false);

      idempotencyStore.save(key, result);
      return ok(result);
    } catch (Exception e) {
      return error(String.valueOf(e.getMessage()));
    }
  }

  private ResolvedContent resolveContent(SendEmailRequest req) throws Exception {
    String template = req.template() != null ? req.template().trim() : null;
    if (template == null || template.isBlank()) {
      if (req.subject() == null || req.body() == null) {
        return ResolvedContent.error("subject e body são obrigatórios sem template");
      }
      return ResolvedContent.plain(null, req.subject(), req.body());
    }
    if (!templateRenderer.isKnownTemplate(template)) {
      return ResolvedContent.error("template inválido: " + template);
    }
    Map<String, Object> vars = parseVars(req.templateVarsJson());
    vars.putIfAbsent("store_name", "Acme Commerce");
    vars.putIfAbsent("support_email", properties.emailFrom());
    List<String> missing = missingVars(template, vars);
    if (!missing.isEmpty()) {
      return ResolvedContent.error("template " + template + " exige template_vars: " + missing);
    }
    EmailTemplateRenderer.Rendered rendered = templateRenderer.render(template, vars);
    String subject = req.subject() != null ? req.subject() : rendered.subject();
    String body = req.body() != null ? req.body() : rendered.text();
    return ResolvedContent.plain(template, subject, body);
  }

  private Map<String, Object> parseVars(String json) throws Exception {
    if (json == null || json.isBlank()) {
      return new HashMap<>();
    }
    return objectMapper.readValue(json, new TypeReference<>() {});
  }

  private static List<String> missingVars(String template, Map<String, Object> vars) {
    List<String> required = REQUIRED_VARS.get(template);
    if (required == null) {
      return List.of();
    }
    return required.stream()
        .filter(
            k -> {
              Object v = vars.get(k);
              return v == null || String.valueOf(v).trim().isEmpty();
            })
        .toList();
  }

  private InboundRow loadInbound(String emailId) {
    List<InboundRow> rows =
        inboxJdbc.query(
            "SELECT id::text, content FROM emails WHERE id = ?::uuid LIMIT 1",
            (rs, rowNum) -> new InboundRow(rs.getString(1), rs.getString(2)),
            emailId);
    return rows.isEmpty() ? null : rows.get(0);
  }

  private Path resolveOutbox() {
    String configured = properties.emailOutboxDir();
    if (configured != null && !configured.isBlank()) {
      return Path.of(configured);
    }
    return Path.of(System.getProperty("java.io.tmpdir"), "lab-email-outbox");
  }

  private static String sendKey(
      String to, String subject, String body, String emailId, String template) {
    try {
      String raw = to + "|" + subject + "|" + body + "|" + (emailId != null ? emailId : "") + "|" + (template != null ? template : "");
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] hash = md.digest(raw.getBytes(StandardCharsets.UTF_8));
      return "send-" + HexFormat.of().formatHex(hash).substring(0, 24);
    } catch (Exception e) {
      return "send-" + UUID.randomUUID();
    }
  }

  private static String replySubject(String original) {
    if (original == null || original.isBlank()) {
      return "Re: seu contato";
    }
    return original.matches("(?i)^re\\s*:") ? original : "Re: " + original;
  }

  private static Map<String, Object> ok(Map<String, Object> body) {
    return body;
  }

  private static Map<String, Object> error(String message) {
    return Map.of("ok", false, "error", message);
  }

  public record SendEmailRequest(
      String to,
      String template,
      String templateVarsJson,
      String subject,
      String body,
      String emailId,
      String inReplyTo,
      String idempotencyKey) {}

  private record InboundRow(String id, String content) {}

  private record ResolvedContent(String template, String subject, String body, String error) {
    static ResolvedContent plain(String template, String subject, String body) {
      return new ResolvedContent(template, subject, body, null);
    }

    static ResolvedContent error(String message) {
      return new ResolvedContent(null, null, null, message);
    }
  }
}