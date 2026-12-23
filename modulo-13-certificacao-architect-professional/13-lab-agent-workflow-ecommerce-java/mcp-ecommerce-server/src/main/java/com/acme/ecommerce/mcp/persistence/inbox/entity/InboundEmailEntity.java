package com.acme.ecommerce.mcp.persistence.inbox.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Recorte de {@code emails} no inbox — só campos da correlação de reply. */
@Entity
@Table(name = "emails")
public class InboundEmailEntity {

  @Id private UUID id;

  @Column(columnDefinition = "text")
  private String content;

  @Column(columnDefinition = "text")
  private String subject;

  @Column(name = "email_from", columnDefinition = "text")
  private String emailFrom;

  @Column(name = "inbound_message_id", columnDefinition = "text")
  private String inboundMessageId;

  public UUID getId() {
    return id;
  }

  public String getContent() {
    return content;
  }

  public String getSubject() {
    return subject;
  }

  public String getEmailFrom() {
    return emailFrom;
  }

  public String getInboundMessageId() {
    return inboundMessageId;
  }
}
