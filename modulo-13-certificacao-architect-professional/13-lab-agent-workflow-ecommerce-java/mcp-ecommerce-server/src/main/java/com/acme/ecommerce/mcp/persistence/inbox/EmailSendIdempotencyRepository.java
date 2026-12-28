package com.acme.ecommerce.mcp.persistence.inbox;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.common.application.SendEmailPayload;
import com.acme.ecommerce.mcp.persistence.inbox.entity.EmailSendIdempotencyEntity;
import com.acme.ecommerce.mcp.persistence.jpa.InboxJpaStore;
import jakarta.persistence.TypedQuery;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
@LabSingletonBean
public class EmailSendIdempotencyRepository {

  private static final String JPQL_BY_KEY =
      "SELECT e FROM EmailSendIdempotencyEntity e WHERE e.idempotencyKey = :key";
  private static final String DEFAULT_STATUS = "sent";

  private final InboxJpaStore jpa;
  private final JsonMapper jsonMapper;

  public EmailSendIdempotencyRepository(InboxJpaStore jpa, JsonMapper jsonMapper) {
    this.jpa = jpa;
    this.jsonMapper = jsonMapper;
  }

  @Transactional(transactionManager = "inboxTransactionManager", readOnly = true)
  public Optional<SendEmailPayload> load(String key) {
    if (key == null || key.isBlank()) {
      return Optional.empty();
    }
    TypedQuery<EmailSendIdempotencyEntity> query =
        jpa.typedQuery(JPQL_BY_KEY, EmailSendIdempotencyEntity.class).setParameter("key", key);
    return jpa.first(query).flatMap(this::toPayload);
  }

  @Transactional(transactionManager = "inboxTransactionManager")
  public void save(String key, SendEmailPayload result) {
    Optional<EmailSendIdempotencyEntity> existing = loadEntity(key);
    EmailSendIdempotencyEntity entity = existing.orElseGet(EmailSendIdempotencyEntity::new);
    entity.setIdempotencyKey(key);
    entity.setStatus(result.status() != null ? result.status() : DEFAULT_STATUS);
    entity.setTemplate(result.template());
    entity.setOrderRef(null);
    entity.setResult(toMap(result));
    if (existing.isEmpty()) {
      jpa.persist(entity);
    } else {
      jpa.merge(entity);
    }
    jpa.flush();
  }

  private Optional<EmailSendIdempotencyEntity> loadEntity(String key) {
    TypedQuery<EmailSendIdempotencyEntity> query =
        jpa.typedQuery(JPQL_BY_KEY, EmailSendIdempotencyEntity.class).setParameter("key", key);
    return jpa.first(query);
  }

  private Optional<SendEmailPayload> toPayload(EmailSendIdempotencyEntity entity) {
    try {
      return Optional.of(jsonMapper.convertValue(entity.getResult(), SendEmailPayload.class));
    } catch (Exception e) {
      return Optional.empty();
    }
  }

  private Map<String, Object> toMap(SendEmailPayload result) {
    try {
      return jsonMapper.convertValue(result, new TypeReference<>() {});
    } catch (Exception e) {
      return Map.of();
    }
  }
}
