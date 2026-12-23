package com.acme.lab.inbox.persistence;

import com.acme.lab.inbox.domain.EmailAttendanceStatus;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class InboxEmailRepository {

  private static final String JPQL_BY_ID = "SELECT e FROM InboxEmailEntity e WHERE e.id = :id";
  private static final String JPQL_BY_SOURCE =
      "SELECT e FROM InboxEmailEntity e WHERE e.sourceKvId = :sourceKvId";
  private static final String JPQL_NOT_QUEUED =
      "SELECT e FROM InboxEmailEntity e WHERE e.queued = false AND e.status = :status";
  private static final String JPQL_MARK_QUEUED =
      """
      UPDATE InboxEmailEntity e
      SET e.queued = true, e.queuedAt = CURRENT_TIMESTAMP
      WHERE e.id = :id
      """;
  private static final String JPQL_MARK_CONSUMED =
      """
      UPDATE InboxEmailEntity e
      SET e.consumedAt = CURRENT_TIMESTAMP, e.status = :status
      WHERE e.id = :id
      """;
  private static final String JPQL_UPDATE_STATUS =
      "UPDATE InboxEmailEntity e SET e.status = :status WHERE e.id = :id";
  private static final String JPQL_INCREMENT_RETRY =
      "UPDATE InboxEmailEntity e SET e.retryCount = e.retryCount + 1 WHERE e.id = :id";

  @PersistenceContext private EntityManager em;

  @Transactional(readOnly = true)
  public Optional<InboxEmailEntity> findById(UUID id) {
    TypedQuery<InboxEmailEntity> query =
        em.createQuery(JPQL_BY_ID, InboxEmailEntity.class).setParameter("id", id);
    return TypedQueries.first(query);
  }

  @Transactional(readOnly = true)
  public Optional<InboxEmailEntity> findBySourceKvId(String sourceKvId) {
    TypedQuery<InboxEmailEntity> query =
        em.createQuery(JPQL_BY_SOURCE, InboxEmailEntity.class)
            .setParameter("sourceKvId", sourceKvId);
    return TypedQueries.first(query);
  }

  @Transactional(readOnly = true)
  public List<InboxEmailEntity> findNotQueuedByStatus(EmailAttendanceStatus status) {
    TypedQuery<InboxEmailEntity> query =
        em.createQuery(JPQL_NOT_QUEUED, InboxEmailEntity.class).setParameter("status", status);
    return query.getResultList();
  }

  @Transactional
  public InboxEmailEntity saveAndFlush(InboxEmailEntity email) {
    InboxEmailEntity managed = email.getId() == null ? persist(email) : em.merge(email);
    em.flush();
    return managed;
  }

  @Transactional
  public int markQueued(UUID id) {
    return executeUpdate(JPQL_MARK_QUEUED, id, null);
  }

  @Transactional
  public int markConsumed(UUID id, EmailAttendanceStatus status) {
    return executeUpdate(JPQL_MARK_CONSUMED, id, status);
  }

  @Transactional
  public int updateStatus(UUID id, EmailAttendanceStatus status) {
    return executeUpdate(JPQL_UPDATE_STATUS, id, status);
  }

  @Transactional
  public int incrementRetry(UUID id) {
    return executeUpdate(JPQL_INCREMENT_RETRY, id, null);
  }

  private InboxEmailEntity persist(InboxEmailEntity email) {
    em.persist(email);
    return email;
  }

  private int executeUpdate(String jpql, UUID id, EmailAttendanceStatus status) {
    var query = em.createQuery(jpql).setParameter("id", id);
    if (status != null) {
      query.setParameter("status", status);
    }
    int updated = query.executeUpdate();
    em.flush();
    em.clear();
    return updated;
  }
}
