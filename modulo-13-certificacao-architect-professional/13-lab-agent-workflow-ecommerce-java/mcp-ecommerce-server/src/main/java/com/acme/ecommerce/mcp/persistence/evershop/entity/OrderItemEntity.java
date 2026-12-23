package com.acme.ecommerce.mcp.persistence.evershop.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "order_item")
public class OrderItemEntity {

  @Id
  @Column(name = "order_item_id")
  private Integer id;

  @Column(name = "order_item_order_id", nullable = false)
  private Integer orderId;

  @Column(name = "product_sku")
  private String productSku;

  @Column(name = "product_name")
  private String productName;

  private Integer qty;

  @Column(name = "product_price")
  private BigDecimal productPrice;

  @Column(name = "final_price")
  private BigDecimal finalPrice;

  @Column(name = "line_total")
  private BigDecimal lineTotal;

  @Column(name = "line_total_incl_tax")
  private BigDecimal lineTotalInclTax;

  @Column(name = "variant_options")
  private String variantOptions;

  public Integer getId() {
    return id;
  }

  public void setId(Integer id) {
    this.id = id;
  }

  public Integer getOrderId() {
    return orderId;
  }

  public void setOrderId(Integer orderId) {
    this.orderId = orderId;
  }

  public String getProductSku() {
    return productSku;
  }

  public void setProductSku(String productSku) {
    this.productSku = productSku;
  }

  public String getProductName() {
    return productName;
  }

  public void setProductName(String productName) {
    this.productName = productName;
  }

  public Integer getQty() {
    return qty;
  }

  public void setQty(Integer qty) {
    this.qty = qty;
  }

  public BigDecimal getProductPrice() {
    return productPrice;
  }

  public void setProductPrice(BigDecimal productPrice) {
    this.productPrice = productPrice;
  }

  public BigDecimal getFinalPrice() {
    return finalPrice;
  }

  public void setFinalPrice(BigDecimal finalPrice) {
    this.finalPrice = finalPrice;
  }

  public BigDecimal getLineTotal() {
    return lineTotal;
  }

  public void setLineTotal(BigDecimal lineTotal) {
    this.lineTotal = lineTotal;
  }

  public BigDecimal getLineTotalInclTax() {
    return lineTotalInclTax;
  }

  public void setLineTotalInclTax(BigDecimal lineTotalInclTax) {
    this.lineTotalInclTax = lineTotalInclTax;
  }

  public String getVariantOptions() {
    return variantOptions;
  }

  public void setVariantOptions(String variantOptions) {
    this.variantOptions = variantOptions;
  }
}