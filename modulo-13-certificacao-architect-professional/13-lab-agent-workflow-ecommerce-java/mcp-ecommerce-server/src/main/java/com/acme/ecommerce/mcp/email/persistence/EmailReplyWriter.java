package com.acme.ecommerce.mcp.email.persistence;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.support.EmailSendConstants;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@LabSingletonBean
public class EmailReplyWriter {

  private final JdbcTemplate inboxJdbc;

  public EmailReplyWriter(@Qualifier("inbox") JdbcTemplate inboxJdbc) {
    this.inboxJdbc = inboxJdbc;
  }

  public Optional<UUID> persist(String emailId, String body) {
    if (emailId == null || emailId.isBlank()) {
      return Optional.empty();
    }
    UUID replyId =
        inboxJdbc.queryForObject(
            EmailSendConstants.SQL_INSERT_REPLY,
            (rs, rowNum) -> UUID.fromString(rs.getString("id")),
            emailId,
            body);
    return Optional.ofNullable(replyId);
  }
}