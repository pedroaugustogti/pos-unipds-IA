package com.acme.lab.inbox.producer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.acme.lab.inbox.domain.EmailAttendanceStatus;
import com.acme.lab.inbox.obs.InboxPipelineEventService;
import com.acme.lab.inbox.persistence.InboxEmailRepository;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import com.acme.lab.inbox.producer.kafka.EmailQueueProducer;
import com.acme.lab.inbox.producer.mailbox.MailboxSource;
import com.acme.lab.inbox.producer.mailbox.PendingMailboxMessage;
import com.acme.lab.inbox.producer.sync.InboxSyncGate;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class SyncAndEnqueueServiceTest {

  private static final String RAW =
      "From: Cliente <cliente@example.com>\r\nMessage-ID: <m1@mail.example>\r\n"
          + "Subject: Pedido 10002\r\n\r\nqual o status?";

  private final List<String> timeline = new ArrayList<>();
  private MailboxSource mailbox;
  private InboxEmailRepository emails;
  private EmailQueueProducer queueProducer;
  private SyncAndEnqueueService service;

  @BeforeEach
  void setUp() {
    mailbox = mock(MailboxSource.class);
    emails = mock(InboxEmailRepository.class);
    queueProducer = mock(EmailQueueProducer.class);
    PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    when(tx.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    doAnswer(inv -> timeline.add("commit")).when(tx).commit(any());
    doAnswer(inv -> timeline.add("publish")).when(queueProducer).publish(any(), any());
    when(emails.saveAndFlush(any()))
        .thenAnswer(
            inv -> {
              InboxEmailEntity e = inv.getArgument(0);
              if (e.getId() == null) {
                e.setId(UUID.randomUUID());
              }
              return e;
            });
    when(emails.findBySourceKvId(any())).thenReturn(Optional.empty());
    service =
        new SyncAndEnqueueService(
            mailbox,
            emails,
            queueProducer,
            mock(InboxPipelineEventService.class),
            new InboxSyncGate(),
            tx,
            null);
  }

  /** E2E 10002: o publish acontecia dentro da transação e o consumer via "email not found". */
  @Test
  void publishes_only_after_insert_is_committed_then_marks_queued() throws Exception {
    when(mailbox.listPending())
        .thenReturn(
            List.of(
                new PendingMailboxMessage(
                    "kv-1", "Pedido 10002", RAW.getBytes(StandardCharsets.UTF_8))));

    var stats = service.syncOnce();

    assertThat(stats.inserted()).isEqualTo(1);
    assertThat(stats.enqueued()).isEqualTo(1);
    assertThat(timeline).containsExactly("commit", "publish");
    var order = inOrder(queueProducer, emails);
    order.verify(queueProducer).publish(any(), any());
    order.verify(emails).markQueued(any());
  }

  @Test
  void new_email_is_not_published_twice_when_stale_query_also_returns_it() throws Exception {
    when(mailbox.listPending())
        .thenReturn(
            List.of(
                new PendingMailboxMessage(
                    "kv-1", "Pedido 10002", RAW.getBytes(StandardCharsets.UTF_8))));
    when(emails.findNotQueuedByStatus(EmailAttendanceStatus.PENDING))
        .thenAnswer(
            inv -> {
              var captor = org.mockito.ArgumentCaptor.forClass(InboxEmailEntity.class);
              verify(emails, org.mockito.Mockito.atLeastOnce()).saveAndFlush(captor.capture());
              return List.of(captor.getValue());
            });

    var stats = service.syncOnce();

    assertThat(stats.enqueued()).isEqualTo(1);
    verify(queueProducer, times(1)).publish(any(), any());
  }
}
