package com.acme.ecommerce.mcp.persistence;

import com.acme.ecommerce.mcp.persistence.entity.SalesOrderEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SalesOrderRepository extends JpaRepository<SalesOrderEntity, Integer> {

  @Query(
      """
      SELECT o FROM SalesOrderEntity o
      WHERE o.orderNumber IN :orderNumbers
         OR CAST(o.uuid AS string) = :raw
         OR (:numericId IS NOT NULL AND o.id = :numericId)
      """)
  Optional<SalesOrderEntity> resolveByRef(
      @Param("orderNumbers") List<String> orderNumbers,
      @Param("raw") String raw,
      @Param("numericId") Integer numericId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
      SELECT o FROM SalesOrderEntity o
      WHERE o.orderNumber IN :orderNumbers
         OR CAST(o.uuid AS string) = :raw
         OR (:numericId IS NOT NULL AND o.id = :numericId)
      """)
  Optional<SalesOrderEntity> resolveByRefForUpdate(
      @Param("orderNumbers") List<String> orderNumbers,
      @Param("raw") String raw,
      @Param("numericId") Integer numericId);

  default Optional<SalesOrderEntity> resolve(OrderRef ref) {
    if (ref.isBlank()) {
      return Optional.empty();
    }
    return resolveByRef(ref.orderNumbers(), ref.raw(), ref.numericOrderId());
  }

  default Optional<SalesOrderEntity> resolveForUpdate(OrderRef ref) {
    if (ref.isBlank()) {
      return Optional.empty();
    }
    return resolveByRefForUpdate(ref.orderNumbers(), ref.raw(), ref.numericOrderId());
  }
}