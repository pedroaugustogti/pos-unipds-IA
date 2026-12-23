package com.acme.ecommerce.mcp.persistence.inbox;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.support.domain.InboundEmail;
import com.acme.ecommerce.mcp.persistence.inbox.entity.InboundEmailEntity;
import com.acme.ecommerce.mcp.persistence.jpa.InboxJpaStore;
import jakarta.persistence.TypedQuery;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@LabSingletonBean
public class InboundEmailRepository {

  private static final String JPQL_BY_ID = "SELECT e FROM InboundEmailEntity e WHERE e.id = :id";

  private final InboxJpaStore jpa;

  public InboundEmailRepository(InboxJpaStore jpa) {
    this.jpa = jpa;
  }

  @Transactional(transactionManager = "inboxTransactionManager", readOnly = true)
  public Optional<InboundEmail> findById(String emailId) {
    UUID id = parseId(emailId);
    if (id == null) {
      return Optional.empty();
    }
    TypedQuery<InboundEmailEntity> query =
        jpa.typedQuery(JPQL_BY_ID, InboundEmailEntity.class).setParameter("id", id);
    return jpa.first(query).map(InboundEmailRepository::toDomain);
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

  private static InboundEmail toDomain(InboundEmailEntity entity) {
    return new InboundEmail(
        entity.getId().toString(),
        entity.getContent(),
        entity.getSubject(),
        entity.getEmailFrom(),
        entity.getInboundMessageId());
  }
}
