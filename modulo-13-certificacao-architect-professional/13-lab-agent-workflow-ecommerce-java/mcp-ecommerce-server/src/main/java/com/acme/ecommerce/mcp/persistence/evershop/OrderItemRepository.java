package com.acme.ecommerce.mcp.persistence.evershop;

import com.acme.ecommerce.mcp.persistence.evershop.entity.OrderItemEntity;
import com.acme.ecommerce.mcp.persistence.jpa.EvershopJpaStore;
import jakarta.persistence.TypedQuery;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class OrderItemRepository {

  private static final String JPQL_BY_ORDER =
      "SELECT i FROM OrderItemEntity i WHERE i.orderId = :orderId ORDER BY i.id ASC";

  private final EvershopJpaStore jpa;

  public OrderItemRepository(EvershopJpaStore jpa) {
    this.jpa = jpa;
  }

  public List<OrderItemEntity> findByOrderIdOrderByIdAsc(Integer orderId) {
    TypedQuery<OrderItemEntity> query =
        jpa.typedQuery(JPQL_BY_ORDER, OrderItemEntity.class).setParameter("orderId", orderId);
    return jpa.list(query);
  }
}
