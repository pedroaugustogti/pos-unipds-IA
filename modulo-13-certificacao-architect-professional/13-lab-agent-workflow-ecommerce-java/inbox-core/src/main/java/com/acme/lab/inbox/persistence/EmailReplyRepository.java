package com.acme.lab.inbox.persistence;

import com.acme.lab.inbox.persistence.entity.EmailReplyEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailReplyRepository extends JpaRepository<EmailReplyEntity, UUID> {

  List<EmailReplyEntity> findByEmailIdOrderByCreatedAtAsc(UUID emailId);
}