package com.acme.lab.inbox.persistence.entity;

import com.acme.lab.inbox.domain.EmailAttendanceStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Atendimento KV/Kafka — {@code db/init/002_emails.sql} + 004–007. Legado migração EML: {@code
 * inbox_messages} ({@code 001_inbox.sql}), sem entidade JPA.
 */
@Entity
@Table(name = "emails", schema = "public")
public class InboxEmailEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(nullable = false, columnDefinition = "text")
  private String content;

  @Column(name = "content_extract", columnDefinition = "text")
  private String contentExtract;

  @Column(columnDefinition = "text")
  private String subject;

  @Column(name = "email_from", columnDefinition = "text")
  private String emailFrom;

  @Column(name = "inbound_message_id", columnDefinition = "text")
  private String inboundMessageId;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "status", nullable = false, columnDefinition = "email_attendance_status")
  private EmailAttendanceStatus status = EmailAttendanceStatus.PENDING;

  @Column(nullable = false)
  private boolean queued = false;

  @Column(name = "queued_at")
  private Instant queuedAt;

  @Column(name = "consumed_at")
  private Instant consumedAt;

  @Column(name = "retry_count", nullable = false)
  private int retryCount = 0;

  @Column(name = "source_kv_id")
  private String sourceKvId;

  @Column(name = "created_at", insertable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", insertable = false, updatable = false)
  private Instant updatedAt;

  @OneToMany(mappedBy = "email", fetch = FetchType.LAZY)
  private List<EmailReplyEntity> replies = new ArrayList<>();

  @OneToMany(mappedBy = "email", fetch = FetchType.LAZY)
  private List<EmailTriageRunEntity> triageRuns = new ArrayList<>();

  public UUID getId() {
    return id;
  }

  public void setId(UUID id) {
    this.id = id;
  }

  public String getContent() {
    return content;
  }

  public void setContent(String content) {
    this.content = content;
  }

  public String getContentExtract() {
    return contentExtract;
  }

  public void setContentExtract(String contentExtract) {
    this.contentExtract = contentExtract;
  }

  public String getSubject() {
    return subject;
  }

  public void setSubject(String subject) {
    this.subject = subject;
  }

  public String getEmailFrom() {
    return emailFrom;
  }

  public void setEmailFrom(String emailFrom) {
    this.emailFrom = emailFrom;
  }

  public String getInboundMessageId() {
    return inboundMessageId;
  }

  public void setInboundMessageId(String inboundMessageId) {
    this.inboundMessageId = inboundMessageId;
  }

  public EmailAttendanceStatus getStatus() {
    return status;
  }

  public void setStatus(EmailAttendanceStatus status) {
    this.status = status;
  }

  public boolean isQueued() {
    return queued;
  }

  public void setQueued(boolean queued) {
    this.queued = queued;
  }

  public Instant getQueuedAt() {
    return queuedAt;
  }

  public void setQueuedAt(Instant queuedAt) {
    this.queuedAt = queuedAt;
  }

  public Instant getConsumedAt() {
    return consumedAt;
  }

  public void setConsumedAt(Instant consumedAt) {
    this.consumedAt = consumedAt;
  }

  public int getRetryCount() {
    return retryCount;
  }

  public void setRetryCount(int retryCount) {
    this.retryCount = retryCount;
  }

  public String getSourceKvId() {
    return sourceKvId;
  }

  public void setSourceKvId(String sourceKvId) {
    this.sourceKvId = sourceKvId;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public List<EmailReplyEntity> getReplies() {
    return replies;
  }

  public List<EmailTriageRunEntity> getTriageRuns() {
    return triageRuns;
  }
}