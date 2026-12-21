package com.acme.lab.inbox.producer.mailbox;

/** Mensagem inbound pronta para INSERT (KV ou FS). */
public record PendingMailboxMessage(String sourceKvId, String subject, byte[] raw) {}