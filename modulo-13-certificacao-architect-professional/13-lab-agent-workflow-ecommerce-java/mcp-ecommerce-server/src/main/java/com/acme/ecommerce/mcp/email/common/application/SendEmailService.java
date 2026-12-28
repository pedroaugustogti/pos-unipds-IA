package com.acme.ecommerce.mcp.email.common.application;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.common.EmailSendConstants;
import com.acme.ecommerce.mcp.email.common.SendIdempotencyKeyFactory.SendEnvelope;
import com.acme.ecommerce.mcp.email.common.SendIdempotencyKeyFactory;
import com.acme.ecommerce.mcp.email.common.config.EmailSendSettings;
import com.acme.ecommerce.mcp.email.common.config.EmailSendSettingsLoader;
import com.acme.ecommerce.mcp.email.common.delivery.EmailDeliveryRequest;
import com.acme.ecommerce.mcp.email.common.delivery.EmailDeliveryResult;
import com.acme.ecommerce.mcp.email.common.delivery.MimeHeaders;
import com.acme.ecommerce.mcp.email.common.delivery.ReplyMimeHeadersBuilder;
import com.acme.ecommerce.mcp.email.common.domain.ResolvedEmailContent;
import com.acme.ecommerce.mcp.email.support.domain.SupportReplyContext;
import com.acme.ecommerce.mcp.email.support.inbound.SupportReplyCorrelator;
import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTransportConnection;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplate;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplateRegistry;
import com.acme.ecommerce.mcp.persistence.inbox.EmailReplyRepository;
import com.acme.ecommerce.mcp.persistence.inbox.EmailSendIdempotencyRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@LabSingletonBean
public class SendEmailService {

  private static final Logger log = LoggerFactory.getLogger(SendEmailService.class);

  private final EmailSendSettingsLoader emailSendSettings;
  private final TypedEmailTemplateRegistry templates;
  private final SupportReplyCorrelator supportReplyCorrelator;
  private final EmailTransportConnection transport;
  private final EmailSendIdempotencyRepository idempotencyStore;
  private final ReplyMimeHeadersBuilder mimeHeadersBuilder;
  private final EmailReplyRepository emailReplyWriter;

  public SendEmailService(
      EmailSendSettingsLoader emailSendSettings,
      TypedEmailTemplateRegistry templates,
      SupportReplyCorrelator supportReplyCorrelator,
      EmailTransportConnection transport,
      EmailSendIdempotencyRepository idempotencyStore,
      ReplyMimeHeadersBuilder mimeHeadersBuilder,
      EmailReplyRepository emailReplyWriter) {
    this.emailSendSettings = emailSendSettings;
    this.templates = templates;
    this.supportReplyCorrelator = supportReplyCorrelator;
    this.transport = transport;
    this.idempotencyStore = idempotencyStore;
    this.mimeHeadersBuilder = mimeHeadersBuilder;
    this.emailReplyWriter = emailReplyWriter;
  }

  public Map<String, Object> send(SendEmailCommand command) {
    Map<String, Object> result = execute(command).toMap();
    log.info(
        "send_email to={} template={} ok={}",
        command.to(),
        command.template(),
        result.get("ok"));
    return result;
  }

  SendEmailResult execute(SendEmailCommand command) {
    try {
      return executeInternal(command);
    } catch (Exception e) {
      return SendEmailResult.failure(String.valueOf(e.getMessage()));
    }
  }

  private SendEmailResult executeInternal(SendEmailCommand command) throws Exception {
    Optional<SendEmailResult> validation = validatePrerequisites(command);
    if (validation.isPresent()) {
      return validation.get();
    }

    ResolvedEmailContent content = resolveContent(command);

    DeliveryPlan plan = buildDeliveryPlan(command, content);
    if (plan.error().isPresent()) {
      return SendEmailResult.failure(plan.error().get());
    }

    String idempotencyKey =
        SendIdempotencyKeyFactory.resolve(
            command.idempotencyKey(),
            new SendEnvelope(
                plan.to(),
                plan.subject(),
                plan.body(),
                plan.emailId(),
                content.template()));

    Optional<SendEmailPayload> cached = idempotencyStore.load(idempotencyKey);
    if (cached.isPresent()) {
      return SendEmailResult.success(cached.get().withReplay(idempotencyKey));
    }
    return dispatch(plan, content.template(), idempotencyKey);
  }

  /**
   * Identifica o template pelo enum, monta a Strategy com os parâmetros da tool e devolve o HTML
   * já com os {{param}} substituídos. Rejeições viram IllegalArgumentException (vira falha no execute).
   */
  private ResolvedEmailContent resolveContent(SendEmailCommand command) throws Exception {
    String requested = StringUtils.hasText(command.template()) ? command.template().trim() : null;
    if (requested == null) {
      if (command.subject() == null || command.body() == null) {
        throw new IllegalArgumentException("subject e body são obrigatórios sem template");
      }
      return ResolvedEmailContent.plain(null, command.subject(), command.body());
    }

    EmailTemplateType type =
        EmailTemplateType.fromTemplateId(requested)
            .orElseThrow(() -> new IllegalArgumentException("template inválido: " + requested));
    TypedEmailTemplate service = templates.service(type);
    TemplateVars vars = templates.prepareVars(type, command.templateVarsJson(), command.to());
    List<String> missing = service.requiredVars().stream().filter(vars::isBlankKey).toList();
    if (!missing.isEmpty()) {
      throw new IllegalArgumentException(
          "template " + type.templateId() + " exige template_vars: " + missing);
    }

    EmailTemplateStrategy strategy = service.strategy(vars.toMap());
    EmailTemplateParams params = strategy.getParams();
    String subject =
        command.subject() != null
            ? command.subject()
            : EmailTemplateUtil.render(strategy.subjectTemplate(), params, false);
    if (command.body() != null) {
      return ResolvedEmailContent.withHtml(type.templateId(), subject, command.body(), null);
    }
    String html = service.renderHtml(params);
    return ResolvedEmailContent.withHtml(
        type.templateId(), subject, EmailTemplateUtil.toText(html), html);
  }

  private Optional<SendEmailResult> validatePrerequisites(SendEmailCommand command) {
    EmailSendSettings settings = emailSendSettings.load();
    if (!StringUtils.hasText(settings.from())) {
      return Optional.of(SendEmailResult.failure(EmailSendConstants.CONFIG_EMAIL_FROM_REQUIRED));
    }
    if (!StringUtils.hasText(command.to())) {
      return Optional.of(SendEmailResult.failure("to é obrigatório"));
    }
    if (settings.isCloudflare()) {
      if (!StringUtils.hasText(settings.cloudflareToken())) {
        return Optional.of(
            SendEmailResult.failure(
                "CLOUDFLARE_API_TOKEN ausente — local/application-secrets.yml"));
      }
      if (!StringUtils.hasText(settings.accountId())) {
        return Optional.of(
            SendEmailResult.failure("acme.mcp.cloudflare.account-id ausente"));
      }
    }
    return Optional.empty();
  }

  private DeliveryPlan buildDeliveryPlan(SendEmailCommand command, ResolvedEmailContent content) {
    String emailId = command.emailId();
    String to = command.to().toLowerCase();
    String subject = content.subject();
    String body = content.body();
    String html = content.html();
    String template = content.template();
    String inReplyTo = command.inReplyTo();

    Optional<String> supportError =
        supportReplyCorrelator.validationError(template, emailId, command.to());
    if (supportError.isPresent()) {
      return DeliveryPlan.withError(supportError.get());
    }

    Optional<SupportReplyContext> reply =
        supportReplyCorrelator.correlate(template, emailId, command.to(), inReplyTo);
    if (reply.isPresent()) {
      SupportReplyContext ctx = reply.get();
      to = ctx.to();
      subject = ctx.subject();
      inReplyTo = ctx.inReplyTo();
    }

    return DeliveryPlan.ready(emailId, to, subject, body, html, inReplyTo);
  }

  private SendEmailResult dispatch(DeliveryPlan plan, String template, String idempotencyKey) {
    EmailSendSettings settings = emailSendSettings.load();
    MimeHeaders headers = mimeHeadersBuilder.build(plan.inReplyTo(), plan.emailId(), template);

    try {
      EmailDeliveryResult delivery =
          transport.deliver(
              new EmailDeliveryRequest(
                  plan.to(), plan.subject(), plan.body(), plan.html(), headers));

      String replyId =
          emailReplyWriter
              .persist(plan.emailId(), plan.body())
              .map(java.util.UUID::toString)
              .orElse(null);

      String status =
          EmailSendSettings.PROVIDER_FILE.equals(delivery.provider())
              ? EmailSendConstants.STATUS_QUEUED_LOCAL
              : EmailSendConstants.STATUS_SENT;

      List<String> delivered =
          delivery.delivered() != null && !delivery.delivered().isEmpty()
              ? delivery.delivered()
              : null;

      SendEmailPayload payload =
          new SendEmailPayload(
              status,
              delivery.provider(),
              settings.from(),
              plan.to(),
              plan.subject(),
              template,
              plan.emailId(),
              plan.inReplyTo(),
              delivery.messageId(),
              delivery.path(),
              replyId,
              idempotencyKey,
              false,
              delivery.fallback() ? true : null,
              delivery.fallbackReason(),
              delivered);

      idempotencyStore.save(idempotencyKey, payload);
      return SendEmailResult.success(payload);
    } catch (Exception e) {
      return SendEmailResult.failure(String.valueOf(e.getMessage()));
    }
  }

  private record DeliveryPlan(
      Optional<String> error,
      String emailId,
      String to,
      String subject,
      String body,
      String html,
      String inReplyTo) {

    static DeliveryPlan withError(String message) {
      return new DeliveryPlan(Optional.of(message), null, null, null, null, null, null);
    }

    static DeliveryPlan ready(
        String emailId, String to, String subject, String body, String html, String inReplyTo) {
      return new DeliveryPlan(Optional.empty(), emailId, to, subject, body, html, inReplyTo);
    }
  }
}