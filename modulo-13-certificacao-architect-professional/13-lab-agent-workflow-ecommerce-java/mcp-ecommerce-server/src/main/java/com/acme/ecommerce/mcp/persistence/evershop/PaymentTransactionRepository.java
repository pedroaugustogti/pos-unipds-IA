package com.acme.ecommerce.mcp.persistence.evershop;

import com.acme.ecommerce.mcp.persistence.evershop.entity.PaymentTransactionEntity;
import com.acme.ecommerce.mcp.persistence.jpa.EvershopJpaStore;
import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class PaymentTransactionRepository {

  private static final String JPQL_BY_ORDER =
      """
      SELECT t FROM PaymentTransactionEntity t
      WHERE t.orderId = :orderId
      ORDER BY t.id ASC
      """;
  private static final String JPQL_BY_ORDER_AND_TX =
      """
      SELECT t FROM PaymentTransactionEntity t
      WHERE t.orderId = :orderId AND t.transactionId = :transactionId
      ORDER BY t.id ASC
      """;

  private final EvershopJpaStore jpa;

  public PaymentTransactionRepository(EvershopJpaStore jpa) {
    this.jpa = jpa;
  }

  @Transactional(readOnly = true)
  public List<PaymentTransactionEntity> findByOrderIdOrderByIdAsc(Integer orderId) {
    TypedQuery<PaymentTransactionEntity> query =
        jpa.typedQuery(JPQL_BY_ORDER, PaymentTransactionEntity.class)
            .setParameter("orderId", orderId);
    return jpa.list(query);
  }

  @Transactional(readOnly = true)
  public Optional<PaymentTransactionEntity> findFirstByOrderIdAndTransactionId(
      Integer orderId, String transactionId) {
    TypedQuery<PaymentTransactionEntity> query =
        jpa.typedQuery(JPQL_BY_ORDER_AND_TX, PaymentTransactionEntity.class)
            .setParameter("orderId", orderId)
            .setParameter("transactionId", transactionId);
    return jpa.first(query);
  }

  @Transactional
  public PaymentTransactionEntity save(PaymentTransactionEntity tx) {
    if (tx.getId() == null) {
      jpa.persist(tx);
      jpa.flush();
      return tx;
    }
    return jpa.merge(tx);
  }
}
