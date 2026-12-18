package com.acme.lab.inbox.persistence;

import com.acme.lab.inbox.domain.EmailAttendanceStatus;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InboxEmailRepository extends JpaRepository<InboxEmailEntity, UUID> {

  Optional<InboxEmailEntity> findBySourceKvId(String sourceKvId);

  @Query("SELECT e FROM InboxEmailEntity e WHERE e.queued = false AND e.status = :status")
  List<InboxEmailEntity> findNotQueuedByStatus(@Param("status") EmailAttendanceStatus status);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      """
      UPDATE InboxEmailEntity e
      SET e.queued = true, e.queuedAt = CURRENT_TIMESTAMP
      WHERE e.id = :id
      """)
  int markQueued(@Param("id") UUID id);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      """
      UPDATE InboxEmailEntity e
      SET e.consumedAt = CURRENT_TIMESTAMP, e.status = :status
      WHERE e.id = :id
      """)
  int markConsumed(@Param("id") UUID id, @Param("status") EmailAttendanceStatus status);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE InboxEmailEntity e SET e.status = :status WHERE e.id = :id")
  int updateStatus(@Param("id") UUID id, @Param("status") EmailAttendanceStatus status);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE InboxEmailEntity e SET e.retryCount = e.retryCount + 1 WHERE e.id = :id")
  int incrementRetry(@Param("id") UUID id);
}