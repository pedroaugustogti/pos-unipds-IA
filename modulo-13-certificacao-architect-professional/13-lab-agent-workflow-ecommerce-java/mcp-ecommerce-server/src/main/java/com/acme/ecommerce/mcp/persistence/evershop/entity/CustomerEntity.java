package com.acme.ecommerce.mcp.persistence.evershop.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "customer")
public class CustomerEntity {

  /** PK EverShop — mesmo valor exposto como {@code customer_id} no MCP. */
  @Id
  @Column(name = "customer_id")
  private Integer id;

  @Column(nullable = false)
  private String email;

  @Column(name = "full_name")
  private String fullName;

  @Column(nullable = false)
  private Integer status;

  @Column(name = "group_id")
  private Integer groupId;

  @Column(name = "created_at")
  private Instant createdAt;

  public Integer getId() {
    return id;
  }

  public void setId(Integer id) {
    this.id = id;
  }

  public String getEmail() {
    return email;
  }

  public void setEmail(String email) {
    this.email = email;
  }

  public String getFullName() {
    return fullName;
  }

  public void setFullName(String fullName) {
    this.fullName = fullName;
  }

  public Integer getStatus() {
    return status;
  }

  public void setStatus(Integer status) {
    this.status = status;
  }

  public Integer getGroupId() {
    return groupId;
  }

  public void setGroupId(Integer groupId) {
    this.groupId = groupId;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }
}