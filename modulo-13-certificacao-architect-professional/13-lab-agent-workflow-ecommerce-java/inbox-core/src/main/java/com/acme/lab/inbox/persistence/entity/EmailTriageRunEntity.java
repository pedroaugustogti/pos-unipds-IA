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
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** {@code db/init/006_emails_source_kv_id.sql} → {@code email_triage_runs}. */
@Entity
@Table(name = "email_triage_runs", schema = "public")
public class EmailTriageRunEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "email_id", nullable = false)
  private UUID emailId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "email_id", nullable = false, insertable = false, updatable = false)
  private InboxEmailEntity email;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> brief;

  @Column(name = "created_at", insertable = false, updatable = false)
  private Instant createdAt;

  public Long getId() {
    return id;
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

  public Map<String, Object> getBrief() {
    return brief;
  }

  public void setBrief(Map<String, Object> brief) {
    this.brief = brief;
  }
}