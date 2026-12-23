package com.acme.lab.inbox.persistence;

import com.acme.lab.inbox.persistence.entity.EmailTriageRunEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class EmailTriageRunRepository {

  private static final String JPQL_LATEST_BY_EMAIL =
      """
      SELECT r FROM EmailTriageRunEntity r
      WHERE r.emailId = :emailId
      ORDER BY r.createdAt DESC
      """;

  @PersistenceContext private EntityManager em;

  @Transactional(readOnly = true)
  public Optional<EmailTriageRunEntity> findFirstByEmailIdOrderByCreatedAtDesc(UUID emailId) {
    TypedQuery<EmailTriageRunEntity> query =
        em.createQuery(JPQL_LATEST_BY_EMAIL, EmailTriageRunEntity.class)
            .setParameter("emailId", emailId);
    return TypedQueries.first(query);
  }

  @Transactional
  public EmailTriageRunEntity save(EmailTriageRunEntity run) {
    if (run.getId() == null) {
      em.persist(run);
      em.flush();
      return run;
    }
    return em.merge(run);
  }
}
