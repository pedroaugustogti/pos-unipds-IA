package com.acme.lab.inbox.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** {@code db/init/003_email_replies.sql} → FK {@code email_id} → {@code emails.id}. */
@Entity
@Table(name = "email_replies", schema = "public")
public class EmailReplyEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "email_id", nullable = false)
  private UUID emailId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "email_id", nullable = false, insertable = false, updatable = false)
  private InboxEmailEntity email;

  @Column(nullable = false, columnDefinition = "text")
  private String content;

  @Column(name = "created_at", insertable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", insertable = false, updatable = false)
  private Instant updatedAt;

  public UUID getId() {
    return id;
  }

  public void setId(UUID id) {
    this.id = id;
  }

  public UUID getEmailId() {
    return emailId;
  }

  public void setEmailId(UUID emailId) {
    this.emailId = emailId;
  }

  public InboxEmailEntity getEmail() {
    return email;
  }

  public void setEmail(InboxEmailEntity email) {
    this.email = email;
    if (email != null) {
      this.emailId = email.getId();
    }
  }

  public String getContent() {
    return content;
  }

  public void setContent(String content) {
    this.content = content;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}