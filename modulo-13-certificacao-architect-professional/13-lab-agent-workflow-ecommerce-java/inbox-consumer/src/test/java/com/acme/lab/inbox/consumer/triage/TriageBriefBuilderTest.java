package com.acme.lab.inbox.consumer.triage;

import com.acme.lab.inbox.intake.InboundIdExtractionResult;
import com.acme.lab.inbox.intake.TriageBriefBuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.acme.lab.inbox.domain.EmailAttendanceStatus;
import com.acme.lab.inbox.domain.triage.TriageBrief;
import com.acme.lab.inbox.persistence.entity.EmailReplyEntity;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TriageBriefBuilderTest {

  @Test
  void focusUsesLastReply() {
    InboxEmailEntity email = new InboxEmailEntity();
    UUID emailId = UUID.randomUUID();
    email.setId(emailId);
    email.setStatus(EmailAttendanceStatus.IN_PROCESS);
    email.setContent(
        "From: buyer@example.com\r\nSubject: Atraso - pedido 10001\r\n\r\nreembolso do pedido 10001");

    EmailReplyEntity reply = new EmailReplyEntity();
    UUID replyId = UUID.randomUUID();
    reply.setId(replyId);
    reply.setEmailId(emailId);
    reply.setContent("Follow-up: atraso na entrega do pedido 10001");

    TriageBrief brief =
        TriageBriefBuilder.build(
            email, List.of(reply), new InboundIdExtractionResult("10001", null, null));
    assertEquals("reply", brief.focus().kind());
    assertEquals(replyId.toString(), brief.focus().id());
    assertEquals(1, brief.replyCount());
    assertEquals("delivery_delay", brief.intent());
    assertEquals("10001", brief.ids().orderId());
  }
}