package com.acme.ecommerce.mcp.persistence.inbox.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "email_replies")
public class EmailReplyEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "email_id", nullable = false)
  private UUID emailId;

  @Column(nullable = false, columnDefinition = "text")
  private String content;

  public UUID getId() {
    return id;
  }

  public void setEmailId(UUID emailId) {
    this.emailId = emailId;
  }

  public void setContent(String content) {
    this.content = content;
  }
}
