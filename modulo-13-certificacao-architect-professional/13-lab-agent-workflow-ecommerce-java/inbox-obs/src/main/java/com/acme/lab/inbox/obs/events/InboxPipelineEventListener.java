package com.acme.lab.inbox.obs.events;

/** Observer (GoF): reage a eventos do pipeline sem acoplar produtores ao JDBC/log. */
public interface InboxPipelineEventListener {

  void onEvent(InboxPipelineEvent event);
}