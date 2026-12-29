package com.acme.lab.hitl;

import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import com.fasterxml.jackson.core.type.TypeReference;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Aprovações HITL em {@code {data-dir}/approvals/{order_id}.json}. O {@code order_id} é sempre o
 * canônico ({@link RefundOrderId}); gravação atômica (temp + move) para o gate nunca ler arquivo
 * pela metade. Uso único: {@link #markConsumed} grava {@code consumed_at} e {@code refund_id} depois
 * de um refund executado.
 */
@Service
public class RefundApprovalStore {

  private final LabProperties labProperties;
  private final ObjectMapper objectMapper;

  public RefundApprovalStore(LabProperties labProperties, ObjectMapper objectMapper) {
    this.labProperties = labProperties;
    this.objectMapper = objectMapper;
  }

  public Optional<RefundApproval> read(String orderId) {
    final Path path;
    try {
      path = approvalPath(orderId);
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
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
    data.put("order_id", args.orderId());
    data.put("amount_cents", args.amountCents());
    data.put("reason_id", args.reasonId());
    data.put("currency", args.currency().toUpperCase());
    data.put("args_hash", RefundArgsHasher.hash(args));
    data.put("approver_role", "finance_ops");
    data.put("approved_by", approver);
    data.put("approved_at", now.toString());
    data.put("expires_at", now.plusSeconds(ttlHours * 3600L).toString());
    data.put("consumed_at", null);
    data.put("refund_id", null);
    Path path = approvalPath(args.orderId());
    writeAtomically(path, data);
    return path;
  }

  /**
   * Marca a aprovação como usada, se existir, ainda não consumida e ligada exatamente a {@code args}.
   *
   * @return {@code true} se gravou {@code consumed_at}
   */
  public synchronized boolean markConsumed(RefundRequest args, String refundId) throws IOException {
    Path path = approvalPath(args.orderId());
    if (!Files.isRegularFile(path)) {
      return false;
    }
    Map<String, Object> data =
        objectMapper.readValue(path.toFile(), new TypeReference<LinkedHashMap<String, Object>>() {});
    Object consumed = data.get("consumed_at");
    if (consumed != null && !String.valueOf(consumed).isBlank()) {
      return false;
    }
    if (!RefundArgsHasher.hash(args).equals(data.get("args_hash"))) {
      return false;
    }
    data.put("consumed_at", Instant.now().toString());
    data.put("refund_id", refundId);
    writeAtomically(path, data);
    return true;
  }

  private void writeAtomically(Path path, Map<String, Object> data) throws IOException {
    Files.createDirectories(path.getParent());
    Path tmp = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".tmp");
    try {
      objectMapper.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), data);
      try {
        Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException e) {
        Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(tmp);
    }
  }

  private Path approvalPath(String orderId) {
    return labProperties
        .dataDirPath()
        .resolve("approvals")
        .resolve(RefundOrderId.normalize(orderId) + ".json");
  }
}