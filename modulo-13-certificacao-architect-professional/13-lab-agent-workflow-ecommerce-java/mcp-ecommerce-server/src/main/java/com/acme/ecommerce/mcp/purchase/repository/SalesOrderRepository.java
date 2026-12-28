package com.acme.ecommerce.mcp.purchase.repository;

import com.acme.ecommerce.mcp.persistence.jpa.EvershopJpaStore;
import com.acme.ecommerce.mcp.purchase.dto.OrderRef;
import com.acme.ecommerce.mcp.purchase.entity.SalesOrderEntity;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class SalesOrderRepository {

  private static final String JPQL_RESOLVE =
      """
      SELECT o FROM SalesOrderEntity o
      WHERE o.orderNumber IN :orderNumbers
         OR CAST(o.uuid AS string) = :raw
         OR (:numericId IS NOT NULL AND o.id = :numericId)
      """;

  private final EvershopJpaStore jpa;

  public SalesOrderRepository(EvershopJpaStore jpa) {
    this.jpa = jpa;
  }

  @Transactional(readOnly = true)
  public Optional<SalesOrderEntity> resolve(OrderRef ref) {
    return resolve(ref, null);
  }

  @Transactional
  public Optional<SalesOrderEntity> resolveForUpdate(OrderRef ref) {
    return resolve(ref, LockModeType.PESSIMISTIC_WRITE);
  }

  @Transactional
  public SalesOrderEntity save(SalesOrderEntity order) {
    return jpa.merge(order);
  }

  private Optional<SalesOrderEntity> resolve(OrderRef ref, LockModeType lockMode) {
    if (ref.isBlank() || ref.orderNumbers().isEmpty()) {
      return Optional.empty();
    }
    TypedQuery<SalesOrderEntity> query =
        jpa.typedQuery(JPQL_RESOLVE, SalesOrderEntity.class)
            .setParameter("orderNumbers", ref.orderNumbers())
            .setParameter("raw", ref.raw())
            .setParameter("numericId", ref.numericOrderId());
    if (lockMode != null) {
      query.setLockMode(lockMode);
    }
    return jpa.first(query);
  }
}
