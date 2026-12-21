package com.acme.ecommerce.mcp.email.application;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.config.EmailSendSettings;
import com.acme.ecommerce.mcp.email.config.EmailSendSettingsLoader;
import com.acme.ecommerce.mcp.email.delivery.EmailDeliveryGateway;
import com.acme.ecommerce.mcp.email.delivery.EmailDeliveryRequest;
import com.acme.ecommerce.mcp.email.delivery.EmailDeliveryResult;
import com.acme.ecommerce.mcp.email.delivery.MimeHeaders;
import com.acme.ecommerce.mcp.email.delivery.ReplyMimeHeadersBuilder;
import com.acme.ecommerce.mcp.email.domain.ResolvedEmailContent;
import com.acme.ecommerce.mcp.email.domain.SupportReplyContext;
import com.acme.ecommerce.mcp.email.inbound.SupportReplyCorrelator;
import com.acme.ecommerce.mcp.email.persistence.EmailReplyWriter;
import com.acme.ecommerce.mcp.email.persistence.EmailSendIdempotencyStore;
import com.acme.ecommerce.mcp.email.support.EmailSendConstants;
import com.acme.ecommerce.mcp.email.support.SendIdempotencyKeyFactory;
import com.acme.ecommerce.mcp.email.support.SendIdempotencyKeyFactory.SendEnvelope;
import com.acme.ecommerce.mcp.email.template.EmailContentResolver;
import com.acme.ecommerce.mcp.email.template.EmailContentResolver.ResolveOutcome;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@LabSingletonBean
public class SendEmailService {

  private final EmailSendSettingsLoader emailSendSettings;
  private final EmailContentResolver contentResolver;
  private final SupportReplyCorrelator supportReplyCorrelator;
  private final EmailDeliveryGateway deliveryGateway;
  private final EmailSendIdempotencyStore idempotencyStore;
  private final ReplyMimeHeadersBuilder mimeHeadersBuilder;
  private final EmailReplyWriter emailReplyWriter;

  public SendEmailService(
      EmailSendSettingsLoader emailSendSettings,
      EmailContentResolver contentResolver,
      SupportReplyCorrelator supportReplyCorrelator,
      EmailDeliveryGateway deliveryGateway,
      EmailSendIdempotencyStore idempotencyStore,
      ReplyMimeHeadersBuilder mimeHeadersBuilder,
      EmailReplyWriter emailReplyWriter) {
    this.emailSendSettings = emailSendSettings;
    this.contentResolver = contentResolver;
    this.supportReplyCorrelator = supportReplyCorrelator;
    this.deliveryGateway = deliveryGateway;
    this.idempotencyStore = idempotencyStore;
    this.mimeHeadersBuilder = mimeHeadersBuilder;
    this.emailReplyWriter = emailReplyWriter;
  }

  public Map<String, Object> send(SendEmailCommand command) {
    return execute(command).toMap();
  }

  SendEmailResult execute(SendEmailCommand command) {
    try {
      return executeInternal(command);
    } catch (Exception e) {
      return SendEmailResult.failure(String.valueOf(e.getMessage()));
    }
  }

  private SendEmailResult executeInternal(SendEmailCommand command) {
    Optional<SendEmailResult> validation = validatePrerequisites(command);
    if (validation.isPresent()) {
      return validation.get();
    }

    ResolveOutcome contentOutcome = contentResolver.resolve(command);
    if (contentOutcome instanceof ResolveOutcome.Rejected rejected) {
      return SendEmailResult.failure(rejected.message());
    }
    ResolvedEmailContent content = ((ResolveOutcome.Resolved) contentOutcome).content();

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
          deliveryGateway.deliver(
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