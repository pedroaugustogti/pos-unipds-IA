package com.acme.lab.inbox.persistence;

import com.acme.lab.inbox.persistence.entity.EmailReplyEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class EmailReplyRepository {

  private static final String JPQL_BY_EMAIL =
      """
      SELECT r FROM EmailReplyEntity r
      WHERE r.emailId = :emailId
      ORDER BY r.createdAt ASC
      """;

  @PersistenceContext private EntityManager em;

  @Transactional(readOnly = true)
  public List<EmailReplyEntity> findByEmailIdOrderByCreatedAtAsc(UUID emailId) {
    TypedQuery<EmailReplyEntity> query =
        em.createQuery(JPQL_BY_EMAIL, EmailReplyEntity.class).setParameter("emailId", emailId);
    return query.getResultList();
  }
}
