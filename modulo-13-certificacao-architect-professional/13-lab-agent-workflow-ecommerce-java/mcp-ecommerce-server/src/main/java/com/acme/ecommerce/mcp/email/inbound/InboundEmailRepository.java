package com.acme.ecommerce.mcp.email.inbound;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.domain.InboundEmail;
import com.acme.ecommerce.mcp.email.support.EmailSendConstants;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@LabSingletonBean
public class InboundEmailRepository {

  private final JdbcTemplate inboxJdbc;

  public InboundEmailRepository(@Qualifier("inbox") JdbcTemplate inboxJdbc) {
    this.inboxJdbc = inboxJdbc;
  }

  public Optional<InboundEmail> findById(String emailId) {
    List<InboundEmail> rows =
        inboxJdbc.query(
            EmailSendConstants.SQL_SELECT_INBOUND,
            (rs, rowNum) ->
                new InboundEmail(
                    rs.getString(1),
                    rs.getString(2),
                    rs.getString(3),
                    rs.getString(4),
                    rs.getString(5)),
            emailId);
    return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
  }
}