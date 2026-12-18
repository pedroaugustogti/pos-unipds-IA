package com.acme.lab.inbox.persistence;

import com.acme.lab.inbox.persistence.entity.EmailTriageRunEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailTriageRunRepository extends JpaRepository<EmailTriageRunEntity, Long> {

  Optional<EmailTriageRunEntity> findFirstByEmailIdOrderByCreatedAtDesc(UUID emailId);
}