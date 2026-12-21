package com.acme.ecommerce.mcp.email.application;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.delivery.FileEmailSender;
import com.acme.ecommerce.mcp.email.delivery.OutboxPathResolver;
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
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Caso de uso send_email — bean singleton no container Spring. */
@Service
@LabSingletonBean
public class SendEmailService {

  private final AcmeMcpProperties properties;
  private final EmailContentResolver contentResolver;
  private final SupportReplyCorrelator supportReplyCorrelator;
  private final FileEmailSender fileEmailSender;
  private final EmailSendIdempotencyStore idempotencyStore;
  private final OutboxPathResolver outboxPathResolver;
  private final ReplyMimeHeadersBuilder mimeHeadersBuilder;
  private final EmailReplyWriter emailReplyWriter;

  public SendEmailService(
      AcmeMcpProperties properties,
      EmailContentResolver contentResolver,
      SupportReplyCorrelator supportReplyCorrelator,
      FileEmailSender fileEmailSender,
      EmailSendIdempotencyStore idempotencyStore,
      OutboxPathResolver outboxPathResolver,
      ReplyMimeHeadersBuilder mimeHeadersBuilder,
      EmailReplyWriter emailReplyWriter) {
    this.properties = properties;
    this.contentResolver = contentResolver;
    this.supportReplyCorrelator = supportReplyCorrelator;
    this.fileEmailSender = fileEmailSender;
    this.idempotencyStore = idempotencyStore;
    this.outboxPathResolver = outboxPathResolver;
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

    return idempotencyStore
        .load(idempotencyKey)
        .map(stored -> replay(stored, idempotencyKey))
        .orElseGet(() -> dispatch(plan, content.template(), idempotencyKey));
  }

  private Optional<SendEmailResult> validatePrerequisites(SendEmailCommand command) {
    if (properties.emailFrom() == null || properties.emailFrom().isBlank()) {
      return Optional.of(SendEmailResult.failure(EmailSendConstants.CONFIG_EMAIL_FROM_REQUIRED));
    }
    if (command.to() == null || command.to().isBlank()) {
      return Optional.of(SendEmailResult.failure("to é obrigatório"));
    }
    return Optional.empty();
  }

  private DeliveryPlan buildDeliveryPlan(SendEmailCommand command, ResolvedEmailContent content) {
    String emailId = command.emailId();
    String to = command.to().toLowerCase();
    String subject = content.subject();
    String body = content.body();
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

    return DeliveryPlan.ready(emailId, to, subject, body, inReplyTo);
  }

  private SendEmailResult replay(Map<String, Object> stored, String idempotencyKey) {
    Map<String, Object> replay = new HashMap<>(stored);
    replay.put(EmailSendConstants.JSON_REPLAYED, true);
    replay.put(EmailSendConstants.JSON_IDEMPOTENCY_KEY, idempotencyKey);
    return new SendEmailResult.Success(replay);
  }

  private SendEmailResult dispatch(DeliveryPlan plan, String template, String idempotencyKey) {
    Map<String, String> headers =
        mimeHeadersBuilder.build(plan.inReplyTo(), plan.emailId(), template);
    Path outbox = outboxPathResolver.resolve();

    try {
      FileEmailSender.Delivery delivery =
          fileEmailSender.send(
              outbox, properties.emailFrom(), plan.to(), plan.subject(), plan.body(), headers);

      String replyId =
          emailReplyWriter
              .persist(plan.emailId(), plan.body())
              .map(java.util.UUID::toString)
              .orElse(null);

      LinkedHashMap<String, Object> result = new LinkedHashMap<>();
      result.put(EmailSendConstants.FIELD_STATUS, EmailSendConstants.STATUS_QUEUED_LOCAL);
      result.put(EmailSendConstants.FIELD_PROVIDER, delivery.provider());
      result.put(EmailSendConstants.FIELD_FROM, properties.emailFrom());
      result.put(EmailSendConstants.FIELD_TO, plan.to());
      result.put(EmailSendConstants.FIELD_SUBJECT, plan.subject());
      result.put(EmailSendConstants.FIELD_TEMPLATE, template);
      result.put(EmailSendConstants.FIELD_EMAIL_ID, plan.emailId());
      result.put(EmailSendConstants.FIELD_IN_REPLY_TO, plan.inReplyTo());
      result.put(EmailSendConstants.FIELD_MESSAGE_ID, delivery.messageId());
      result.put(EmailSendConstants.FIELD_OUTBOX_PATH, delivery.path());
      result.put(EmailSendConstants.FIELD_REPLY_ID, replyId);
      result.put(EmailSendConstants.JSON_IDEMPOTENCY_KEY, idempotencyKey);
      result.put(EmailSendConstants.JSON_REPLAYED, false);

      idempotencyStore.save(idempotencyKey, result);
      return SendEmailResult.success(result);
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
      String inReplyTo) {

    static DeliveryPlan withError(String message) {
      return new DeliveryPlan(Optional.of(message), null, null, null, null, null);
    }

    static DeliveryPlan ready(
        String emailId, String to, String subject, String body, String inReplyTo) {
      return new DeliveryPlan(Optional.empty(), emailId, to, subject, body, inReplyTo);
    }
  }
}