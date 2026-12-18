package com.acme.lab.inbox.obs;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Append-only {@code ecommerce_obs.process_events} (paridade {@code process-events-repository.mjs}). */
@Repository
@ConditionalOnBean(name = "obsJdbcTemplate")
public class ProcessEventWriter {

  private static final Pattern UUID_RE =
      Pattern.compile(
          "^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$",
          Pattern.CASE_INSENSITIVE);

  private static final Set<String> PAYLOAD_DROP =
      Set.of("phase", "durationMs", "correlationId", "error", "brief");

  private final JdbcTemplate jdbc;
  private final ObjectMapper objectMapper;

  public ProcessEventWriter(
      @Qualifier("obsJdbcTemplate") JdbcTemplate jdbc, ObjectMapper objectMapper) {
    this.jdbc = jdbc;
    this.objectMapper = objectMapper;
  }

  public void append(ProcessEvent event) throws JsonProcessingException {
    String rawId =
        event.emailId() != null
            ? event.emailId().toString()
            : event.correlationId() != null ? event.correlationId() : null;
    UUID emailId = rawId != null && UUID_RE.matcher(rawId).matches() ? UUID.fromString(rawId) : null;
    String correlation = event.correlationId() != null ? event.correlationId() : rawId;
    String payloadJson = objectMapper.writeValueAsString(sanitize(event.payload()));

    jdbc.update(
        """
        INSERT INTO process_events
          (email_id, ts, service, phase, level, duration_ms, correlation_id, payload)
        VALUES
          (?, COALESCE(?, now()), ?, ?, ?, ?, ?, ?::jsonb)
        """,
        emailId,
        event.ts() != null ? java.sql.Timestamp.from(event.ts()) : null,
        event.service(),
        event.phase(),
        event.level() != null ? event.level() : "info",
        event.durationMs(),
        correlation,
        payloadJson);
  }

  private static Map<String, Object> sanitize(Map<String, Object> fields) {
    Map<String, Object> out = new LinkedHashMap<>();
    if (fields == null) {
      return out;
    }
    for (Map.Entry<String, Object> e : fields.entrySet()) {
      if (PAYLOAD_DROP.contains(e.getKey())
          || "content".equals(e.getKey())
          || "raw".equals(e.getKey())) {
        continue;
      }
      Object v = e.getValue();
      if (v instanceof String s && s.length() > 500) {
        out.put(e.getKey(), s.substring(0, 497) + "…");
      } else {
        out.put(e.getKey(), v);
      }
    }
    if (fields.get("error") != null) {
      out.put("error", String.valueOf(fields.get("error")).substring(0, Math.min(500, String.valueOf(fields.get("error")).length())));
    }
    return out;
  }

  public record ProcessEvent(
      UUID emailId,
      Instant ts,
      String service,
      String phase,
      String level,
      Integer durationMs,
      String correlationId,
      Map<String, Object> payload) {}
}