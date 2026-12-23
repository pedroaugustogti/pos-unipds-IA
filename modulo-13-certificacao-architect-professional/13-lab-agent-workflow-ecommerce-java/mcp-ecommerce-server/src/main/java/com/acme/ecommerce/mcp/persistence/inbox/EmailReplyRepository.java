package com.acme.ecommerce.mcp.persistence.inbox;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.persistence.inbox.entity.EmailReplyEntity;
import com.acme.ecommerce.mcp.persistence.jpa.InboxJpaStore;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@LabSingletonBean
public class EmailReplyRepository {

  private final InboxJpaStore jpa;

  public EmailReplyRepository(InboxJpaStore jpa) {
    this.jpa = jpa;
  }

  @Transactional(transactionManager = "inboxTransactionManager")
  public Optional<UUID> persist(String emailId, String body) {
    UUID inboundId = parseId(emailId);
    if (inboundId == null || body == null) {
      return Optional.empty();
    }
    EmailReplyEntity reply = new EmailReplyEntity();
    reply.setEmailId(inboundId);
    reply.setContent(body);
    jpa.persist(reply);
    jpa.flush();
    return Optional.ofNullable(reply.getId());
  }

  private static UUID parseId(String emailId) {
    if (emailId == null || emailId.isBlank()) {
      return null;
    }
    try {
      return UUID.fromString(emailId.trim());
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }
}
