package com.acme.lab.inbox.consumer.triage;

import com.acme.lab.inbox.domain.triage.TriageBrief;
import com.acme.lab.inbox.intake.TriageBriefBuilder;
import com.acme.lab.inbox.obs.InboxPipelineEventService;
import com.acme.lab.inbox.persistence.EmailReplyRepository;
import com.acme.lab.inbox.persistence.entity.EmailReplyEntity;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class TriageBriefAssembler {

  private final EmailReplyRepository emailReplyRepository;
  private final InboxPipelineEventService events;

  public TriageBriefAssembler(
      EmailReplyRepository emailReplyRepository, InboxPipelineEventService events) {
    this.emailReplyRepository = emailReplyRepository;
    this.events = events;
  }

  public TriageBrief build(InboxEmailEntity email) {
    List<EmailReplyEntity> replies =
        emailReplyRepository.findByEmailIdOrderByCreatedAtAsc(email.getId());
    events.dbLoadHistory(email.getId(), replies.size());
    events.buildTriageBrief(email.getId());
    return TriageBriefBuilder.build(email, replies);
  }
}