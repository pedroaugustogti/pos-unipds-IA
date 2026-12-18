package com.acme.lab.hitl;

import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class RefundApprovalStore {

  private final LabProperties labProperties;
  private final ObjectMapper objectMapper;

  public RefundApprovalStore(LabProperties labProperties, ObjectMapper objectMapper) {
    this.labProperties = labProperties;
    this.objectMapper = objectMapper;
  }

  public Optional<RefundApproval> read(String orderId) {
    Path path = approvalPath(orderId);
    if (!Files.isRegularFile(path)) {
      return Optional.empty();
    }
    try {
      return Optional.of(objectMapper.readValue(path.toFile(), RefundApproval.class));
    } catch (IOException e) {
      return Optional.of(new RefundApproval(false, null, null, null, true));
    }
  }

  public Path writeApproval(
      String orderId,
      long amountCents,
      String reasonId,
      String currency,
      String approver,
      int ttlHours)
      throws IOException {
    RefundRequest args = new RefundRequest(orderId, amountCents, reasonId, currency);
    Instant now = Instant.now();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("approved", true);
    data.put("order_id", orderId);
    data.put("amount_cents", amountCents);
    data.put("reason_id", reasonId);
    data.put("currency", args.currency().toUpperCase());
    data.put("args_hash", RefundArgsHasher.hash(args));
    data.put("approver_role", "finance_ops");
    data.put("approved_by", approver);
    data.put("approved_at", now.toString());
    data.put("expires_at", now.plusSeconds(ttlHours * 3600L).toString());
    data.put("consumed_at", null);
    data.put("refund_id", null);
    Path path = approvalPath(orderId);
    Files.createDirectories(path.getParent());
    objectMapper.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), data);
    return path;
  }

  private Path approvalPath(String orderId) {
    return Path.of(labProperties.nodeLabRoot(), "data", "approvals", orderId + ".json");
  }
}