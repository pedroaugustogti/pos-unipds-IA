package com.acme.ecommerce.mcp.email.persistence;

import com.acme.ecommerce.mcp.config.LabSingletonBean;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Component
@LabSingletonBean
public class EmailSendIdempotencyStore {

  private final JdbcTemplate inboxJdbc;
  private final JsonMapper jsonMapper;

  public EmailSendIdempotencyStore(
      @Qualifier("inbox") JdbcTemplate inboxJdbc, JsonMapper jsonMapper) {
    this.inboxJdbc = inboxJdbc;
    this.jsonMapper = jsonMapper;
  }

  public Optional<Map<String, Object>> load(String key) {
    List<String> rows =
        inboxJdbc.query(
            "SELECT result::text FROM email_send_idempotency WHERE idempotency_key = ? LIMIT 1",
            (rs, rowNum) -> rs.getString(1),
            key);
    if (rows.isEmpty()) {
      return Optional.empty();
    }
    try {
      return Optional.of(jsonMapper.readValue(rows.get(0), new TypeReference<>() {}));
    } catch (Exception e) {
      return Optional.empty();
    }
  }

  public void save(String key, Map<String, Object> result) {
    String status = String.valueOf(result.getOrDefault("status", "sent"));
    String template = result.get("template") != null ? String.valueOf(result.get("template")) : null;
    String orderRef = result.get("order_ref") != null ? String.valueOf(result.get("order_ref")) : null;
    String json;
    try {
      json = jsonMapper.writeValueAsString(result);
    } catch (Exception e) {
      json = "{}";
    }
    inboxJdbc.update(
        """
        INSERT INTO email_send_idempotency (idempotency_key, status, template, order_ref, result)
        VALUES (?, ?, ?, ?, ?::jsonb)
        ON CONFLICT (idempotency_key) DO UPDATE SET
          status = EXCLUDED.status,
          template = EXCLUDED.template,
          order_ref = EXCLUDED.order_ref,
          result = EXCLUDED.result,
          updated_at = now()
        """,
        key,
        status,
        template,
        orderRef,
        json);
  }
}