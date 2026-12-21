package com.acme.lab.inbox.producer.mailbox;

import java.io.IOException;
import java.util.List;

public interface MailboxSource {

  List<PendingMailboxMessage> listPending() throws IOException;
}