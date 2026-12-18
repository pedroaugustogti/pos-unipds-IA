package com.acme.lab.inbox.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "email_triage_runs")
public class EmailTriageRunEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "email_id", nullable = false)
  private UUID emailId;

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

  public Map<String, Object> getBrief() {
    return brief;
  }

  public void setBrief(Map<String, Object> brief) {
    this.brief = brief;
  }
}