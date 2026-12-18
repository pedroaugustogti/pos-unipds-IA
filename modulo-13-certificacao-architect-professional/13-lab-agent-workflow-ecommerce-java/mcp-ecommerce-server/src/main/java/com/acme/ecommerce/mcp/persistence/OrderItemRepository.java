package com.acme.ecommerce.mcp.persistence;

import com.acme.ecommerce.mcp.persistence.entity.OrderItemEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItemEntity, Integer> {

  List<OrderItemEntity> findByOrderIdOrderByIdAsc(Integer orderId);
}