package com.acme.lab.refund.approval;

import com.acme.lab.inbox.approval.ApprovalTokens;
import com.acme.lab.inbox.approval.ApprovalTokens.Action;
import com.acme.lab.inbox.approval.ApprovalTokens.Claims;
import com.acme.lab.refund.approval.ApprovalRepository.RequestRow;
import com.acme.lab.refund.approval.ApprovalRepository.TokenRow;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Decisão de aprovação de reembolso. Regras, nesta ordem, para revisar e para aprovar:
 *
 * <ol>
 *   <li>token com assinatura válida (HMAC com o segredo do PC), da mesma solicitação e ação APPROVE;
 *   <li>token existente no banco, com o mesmo hash dos argumentos e ainda não usado;
 *   <li>solicitação ainda pendente (PENDING ou NOTIFIED);
 *   <li>pagamento do pedido capturado no evershop.
 * </ol>
 *
 * <p>Revisar (GET) nunca muda estado. Aprovar (POST) grava APPROVED e marca o token como usado na mesma
 * transação. Cada tentativa, inclusive recusada, vira linha em refund_approval_events.
 */
@Service
public class ApprovalService {

  /** payment_status que conta como pagamento capturado (mesmo critério do reembolso no MCP). */
  static final Set<String> CAPTURED_PAYMENT = Set.of("paid", "processing", "partially_refunded");

  public enum Outcome {
    /** Válido para revisar ou aprovar. */
    OK,
    /** Token ausente, adulterado, de outra solicitação/ação ou não emitido. */
    INVALID,
    /** Token já usado. */
    ALREADY_USED,
    /** Solicitação já decidida, consumida ou inexistente no estado aberto. */
    NOT_PENDING,
    /** Pagamento do pedido não capturado no evershop. */
    PAYMENT_NOT_CAPTURED,
    /** Aprovado agora. */
    APPROVED
  }

  /** Quem fez a tentativa: login e dados da requisição, para a trilha. */
  public record Client(String actor, String ip, String forwardedFor, String userAgent) {}

  /** Resultado da revisão: o que a página precisa para mostrar o resumo e o botão. */
  public record Review(Outcome outcome, RequestRow request, String paymentStatus) {
    public boolean canApprove() {
      return outcome == Outcome.OK && isCaptured(paymentStatus);
    }
  }

  static boolean isCaptured(String paymentStatus) {
    return paymentStatus != null && CAPTURED_PAYMENT.contains(paymentStatus);
  }

  private record Checked(Outcome outcome, RequestRow request, TokenRow token) {}

  private final ApprovalRepository repository;
  private final OrderPaymentReader payments;
  private final ApprovalProperties props;
  private final TransactionTemplate tx;

  public ApprovalService(
      ApprovalRepository repository,
      OrderPaymentReader payments,
      ApprovalProperties props,
      PlatformTransactionManager inboxTransactionManager) {
    this.repository = repository;
    this.payments = payments;
    this.props = props;
    this.tx = new TransactionTemplate(inboxTransactionManager);
    if (props.tokenSecret() == null || props.tokenSecret().length() < 32) {
      throw new IllegalStateException(
          "ACME_APPROVAL_TOKEN_SECRET ausente ou curto: defina no PC (mínimo 32 caracteres)");
    }
  }

  /** Revisão (GET): confere o token e mostra o estado. Não grava decisão. */
  public Review review(UUID requestId, String token, Client client) {
    Checked c = check(requestId, token);
    if (c.outcome() != Outcome.OK) {
      log(requestId, "review", c.outcome(), client, null);
      return new Review(c.outcome(), c.request(), null);
    }
    String paymentStatus = payments.paymentStatus(c.request().orderNumber()).orElse(null);
    Outcome shown = isCaptured(paymentStatus) ? Outcome.OK : Outcome.PAYMENT_NOT_CAPTURED;
    log(requestId, "review", shown, client, "payment_status=" + paymentStatus);
    return new Review(shown, c.request(), paymentStatus);
  }

  /** Aprovação (POST): só aprova com token válido, não usado, solicitação aberta e pagamento capturado. */
  public Outcome approve(UUID requestId, String token, Client client) {
    Checked c = check(requestId, token);
    if (c.outcome() != Outcome.OK) {
      log(requestId, "approve", c.outcome(), client, null);
      return c.outcome();
    }
    String paymentStatus = payments.paymentStatus(c.request().orderNumber()).orElse(null);
    if (!isCaptured(paymentStatus)) {
      log(requestId, "approve", Outcome.PAYMENT_NOT_CAPTURED, client, "payment_status=" + paymentStatus);
      return Outcome.PAYMENT_NOT_CAPTURED;
    }
    Outcome result =
        tx.execute(
            status -> {
              if (repository.markTokenUsed(c.token().id()) != 1) {
                status.setRollbackOnly();
                return Outcome.ALREADY_USED;
              }
              if (repository.markApproved(requestId, client.actor()) != 1) {
                status.setRollbackOnly();
                return Outcome.NOT_PENDING;
              }
              return Outcome.APPROVED;
            });
    log(requestId, "approve", result, client, null);
    return result;
  }

  private Checked check(UUID requestId, String token) {
    Optional<Claims> claims = ApprovalTokens.verify(props.tokenSecret(), token);
    if (claims.isEmpty()) {
      return new Checked(Outcome.INVALID, null, null);
    }
    Claims cl = claims.get();
    if (!requestId.equals(cl.requestId()) || cl.action() != Action.APPROVE) {
      return new Checked(Outcome.INVALID, null, null);
    }
    Optional<TokenRow> stored = repository.findTokenByHash(ApprovalTokens.sha256Hex(token));
    if (stored.isEmpty() || !requestId.equals(stored.get().requestId())) {
      return new Checked(Outcome.INVALID, null, null);
    }
    Optional<RequestRow> request = repository.findRequest(requestId);
    if (request.isEmpty() || !request.get().argsHash().equals(cl.argsHash())) {
      return new Checked(Outcome.INVALID, request.orElse(null), null);
    }
    if (stored.get().used()) {
      return new Checked(Outcome.ALREADY_USED, request.get(), stored.get());
    }
    String status = request.get().status();
    if (!"PENDING".equals(status) && !"NOTIFIED".equals(status)) {
      return new Checked(Outcome.NOT_PENDING, request.get(), stored.get());
    }
    return new Checked(Outcome.OK, request.get(), stored.get());
  }

  private void log(UUID requestId, String action, Outcome outcome, Client client, String detail) {
    UUID known = repository.findRequest(requestId).isPresent() ? requestId : null;
    repository.event(
        known,
        action,
        outcome.name(),
        client.actor(),
        client.ip(),
        client.forwardedFor(),
        client.userAgent(),
        detail);
  }
}
