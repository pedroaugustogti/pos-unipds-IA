package com.acme.lab.inbox.consumer.triage;

import com.acme.lab.inbox.domain.triage.TriageBrief;
import com.acme.lab.inbox.intake.InboundIdExtractionPort;
import com.acme.lab.inbox.intake.InboundIdExtractionRequest;
import com.acme.lab.inbox.intake.InboundIdExtractionResult;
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
  private final InboundIdExtractionPort idExtraction;

  public TriageBriefAssembler(
      EmailReplyRepository emailReplyRepository,
      InboxPipelineEventService events,
      InboundIdExtractionPort idExtraction) {
    this.emailReplyRepository = emailReplyRepository;
    this.events = events;
    this.idExtraction = idExtraction;
  }

  public TriageBrief build(InboxEmailEntity email) {
    List<EmailReplyEntity> replies =
        emailReplyRepository.findByEmailIdOrderByCreatedAtAsc(email.getId());
    events.dbLoadHistory(email.getId(), replies.size());
    InboundIdExtractionRequest extractReq =
        TriageBriefBuilder.extractionRequest(email, replies);
    InboundIdExtractionResult extracted = idExtraction.extract(extractReq);
    events.buildTriageBrief(email.getId());
    return TriageBriefBuilder.build(email, replies, extracted);
  }
}