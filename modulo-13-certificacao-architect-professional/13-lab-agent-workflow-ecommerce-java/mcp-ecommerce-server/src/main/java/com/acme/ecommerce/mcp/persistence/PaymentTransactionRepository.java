package com.acme.ecommerce.mcp.persistence;

import com.acme.ecommerce.mcp.persistence.entity.PaymentTransactionEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentTransactionRepository
    extends JpaRepository<PaymentTransactionEntity, Integer> {

  List<PaymentTransactionEntity> findByOrderIdOrderByIdAsc(Integer orderId);

  Optional<PaymentTransactionEntity> findFirstByOrderIdAndTransactionId(
      Integer orderId, String transactionId);
}