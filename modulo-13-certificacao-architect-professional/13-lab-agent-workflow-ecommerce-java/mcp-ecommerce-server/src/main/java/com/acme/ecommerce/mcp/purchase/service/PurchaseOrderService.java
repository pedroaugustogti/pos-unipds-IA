package com.acme.ecommerce.mcp.purchase.service;

import com.acme.ecommerce.mcp.payments.repository.PaymentTransactionRepository;
import com.acme.ecommerce.mcp.purchase.dto.OrderRef;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import com.acme.ecommerce.mcp.purchase.entity.CustomerEntity;
import com.acme.ecommerce.mcp.purchase.repository.CustomerRepository;
import com.acme.ecommerce.mcp.purchase.repository.OrderItemRepository;
import com.acme.ecommerce.mcp.purchase.repository.SalesOrderRepository;
import com.acme.ecommerce.mcp.support.OrderOwnership.OwnershipResult;
import com.acme.ecommerce.mcp.support.OrderOwnership;
import com.acme.ecommerce.mcp.support.ToolFailure;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Consultas de cliente e pedido, somente leitura. Subgrupo purchase. */
@Service
public class PurchaseOrderService {

  private final CustomerRepository customers;
  private final SalesOrderRepository orders;
  private final OrderItemRepository orderItems;
  private final PaymentTransactionRepository transactions;
  private final OrderMcpMapper mapper;

  public PurchaseOrderService(
      CustomerRepository customers,
      SalesOrderRepository orders,
      OrderItemRepository orderItems,
      PaymentTransactionRepository transactions,
      OrderMcpMapper mapper) {
    this.customers = customers;
    this.orders = orders;
    this.orderItems = orderItems;
    this.transactions = transactions;
    this.mapper = mapper;
  }

  public Map<String, Object> lookupCustomer(String claimantEmail, String customerId) {
    String claim = OrderOwnership.normalizeEmail(claimantEmail);
    CustomerEntity customer =
        customerId != null && !customerId.isBlank()
            ? customers.findById(parseEverShopCustomerId(customerId)).orElse(null)
            : customers.findByEmailKey(claim).orElse(null);
    if (customer == null) {
      throw new ToolFailure("Cliente não encontrado para este e-mail");
    }
    if (!OrderOwnership.normalizeEmail(customer.getEmail()).equals(claim)) {
      throw new ToolFailure(
          "ownership_mismatch: o e-mail do solicitante não corresponde ao cadastro");
    }
    return mapper.toCustomerLookup(customer);
  }

  public Map<String, Object> lookupOrder(String orderId, String claimantEmail) {
    Map<String, Object> order = requireOrder(orderId);
    OwnershipResult ownership =
        OrderOwnership.assertOrderClaimant((String) order.get("customer_email"), claimantEmail);
    if (!ownership.ok()) {
      throw new ToolFailure(ownership.error());
    }
    return order;
  }

  public Optional<Map<String, Object>> findOrder(String orderRef) {
    return findOrderDetail(orderRef).map(OrderDetail::toToolMap);
  }

  public Optional<OrderDetail> findOrderDetail(String orderRef) {
    OrderRef ref = OrderRef.parse(orderRef);
    if (ref.isBlank()) {
      return Optional.empty();
    }
    return orders
        .resolve(ref)
        .map(
            order ->
                mapper.toOrderDetail(
                    order,
                    orderItems.findByOrderIdOrderByIdAsc(order.getId()),
                    transactions.findByOrderIdOrderByIdAsc(order.getId())));
  }

  private Map<String, Object> requireOrder(String orderRef) {
    return findOrder(orderRef)
        .orElseThrow(() -> new ToolFailure("Pedido " + orderRef + " não encontrado"));
  }

  private static Integer parseEverShopCustomerId(String customerId) {
    try {
      return Integer.valueOf(customerId.trim());
    } catch (NumberFormatException ex) {
      throw new ToolFailure("customer_id deve ser o customer_id numérico EverShop");
    }
  }
}
