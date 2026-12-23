package com.acme.ecommerce.mcp.email.support.inbound;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.support.domain.InboundEmail;
import com.acme.ecommerce.mcp.email.support.domain.SupportReplyContext;
import com.acme.ecommerce.mcp.email.support.SupportEmailConstants;
import com.acme.ecommerce.mcp.persistence.inbox.InboundEmailRepository;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Valida reply de suporte contra o inbound e monta threading MIME. */
@Component
@LabSingletonBean
public class SupportReplyCorrelator {

  private static final Pattern REPLY_PREFIX = Pattern.compile(SupportEmailConstants.RE_SUBJECT_PATTERN);

  private final InboundEmailRepository inboundEmails;

  public SupportReplyCorrelator(InboundEmailRepository inboundEmails) {
    this.inboundEmails = inboundEmails;
  }

  public boolean isSupportReplyTemplate(String template) {
    return template != null && SupportEmailConstants.SUPPORT_REPLY_TEMPLATES.contains(template);
  }

  public Optional<SupportReplyContext> correlate(
      String template, String emailId, String requestedTo, String requestedInReplyTo) {
    if (!isSupportReplyTemplate(template)) {
      return Optional.empty();
    }
    if (emailId == null || emailId.isBlank()) {
      return Optional.empty();
    }
    InboundEmail inbound = inboundEmails.findById(emailId).orElse(null);
    if (inbound == null) {
      return Optional.empty();
    }
    return Optional.of(buildContext(inbound, requestedTo, requestedInReplyTo));
  }

  public Optional<String> validationError(String template, String emailId, String requestedTo) {
    if (!isSupportReplyTemplate(template)) {
      return Optional.empty();
    }
    if (emailId == null || emailId.isBlank()) {
      return Optional.of("send_email (suporte) exige email_id do inbound");
    }
    Optional<InboundEmail> inbound = inboundEmails.findById(emailId);
    if (inbound.isEmpty()) {
      return Optional.of("inbound email_id não encontrado: " + emailId);
    }
    return validateRecipient(requestedTo, inbound.get());
  }

  private Optional<String> validateRecipient(String requestedTo, InboundEmail inbound) {
    String inboundFrom = resolveFromAddress(inbound);
    if (inboundFrom == null) {
      return Optional.empty();
    }
    String normalizedTo = requestedTo != null ? requestedTo.toLowerCase() : "";
    if (!normalizedTo.isBlank() && !normalizedTo.equalsIgnoreCase(inboundFrom)) {
      return Optional.of("to deve ser o From do inbound (" + inboundFrom + ")");
    }
    return Optional.empty();
  }

  private SupportReplyContext buildContext(
      InboundEmail inbound, String requestedTo, String requestedInReplyTo) {
    String inboundFrom = resolveFromAddress(inbound);
    String messageId = resolveMessageId(inbound);
    String inboundSubject =
        firstNonBlank(inbound.subject(), InboundEmailParse.extractSubject(inbound.rawContent()));
    String inReplyTo = requestedInReplyTo != null ? requestedInReplyTo : messageId;
    String subject = replySubject(inboundSubject);
    String to =
        inboundFrom != null
            ? inboundFrom
            : (requestedTo != null ? requestedTo.toLowerCase() : null);
    return new SupportReplyContext(to, subject, inReplyTo);
  }

  static String replySubject(String original) {
    if (original == null || original.isBlank()) {
      return SupportEmailConstants.DEFAULT_REPLY_SUBJECT;
    }
    return REPLY_PREFIX.matcher(original).lookingAt()
        ? original
        : SupportEmailConstants.RE_SUBJECT_PREFIX + original;
  }

  private static String resolveFromAddress(InboundEmail inbound) {
    return firstNonBlank(
        inbound.emailFrom(), InboundEmailParse.extractFromAddress(inbound.rawContent()));
  }

  private static String resolveMessageId(InboundEmail inbound) {
    String id =
        firstNonBlank(
            inbound.inboundMessageId(),
            InboundEmailParse.extractMessageId(inbound.rawContent()));
    return id != null ? id : labSyntheticMessageId(inbound.id());
  }

  static String labSyntheticMessageId(String emailId) {
    if (emailId == null || emailId.isBlank()) {
      return null;
    }
    return SupportEmailConstants.SYNTHETIC_MESSAGE_ID_PREFIX
        + emailId.trim()
        + SupportEmailConstants.SYNTHETIC_MESSAGE_ID_DOMAIN;
  }

  private static String firstNonBlank(String primary, String fallback) {
    if (primary != null && !primary.isBlank()) {
      return primary;
    }
    if (fallback != null && !fallback.isBlank()) {
      return fallback;
    }
    return null;
  }
}