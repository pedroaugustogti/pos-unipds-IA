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
 * Decisão sobre o reembolso acima do limite: aprovar ou recusar. Para cada ação, nesta ordem:
 *
 * <ol>
 *   <li>token com assinatura válida (HMAC com o segredo do PC), da mesma solicitação, com a ação esperada;
 *   <li>token existente no banco, com o mesmo hash, ainda não usado, e argumentos iguais aos da solicitação;
 *   <li>solicitação ainda aberta (PENDING ou NOTIFIED);
 *   <li>para aprovar, além disso, pagamento do pedido capturado no evershop. Recusar não exige pagamento.
 * </ol>
 *
 * <p>Revisar (GET) nunca muda estado. Aprovar ou recusar (POST) grava a decisão e marca o token como usado
 * na mesma transação. Cada tentativa, inclusive recusada, vira linha em refund_approval_events.
 */
@Service
public class ApprovalService {

  /** payment_status que conta como pagamento capturado (mesmo critério do reembolso no MCP). */
  static final Set<String> CAPTURED_PAYMENT =
      Set.of("paid", "stripe_captured", "processing", "partially_refunded", "stripe_partial_refunded");

  public enum Outcome {
    /** Válido para a ação pedida. */
    OK,
    /** Token ausente, adulterado, de outra solicitação ou de outra ação. */
    INVALID,
    /** Token já usado. */
    ALREADY_USED,
    /** Solicitação já decidida, consumida ou inexistente no estado aberto. */
    NOT_PENDING,
    /** Pagamento do pedido não capturado no evershop (só afeta aprovar). */
    PAYMENT_NOT_CAPTURED,
    /** Aprovado agora. */
    APPROVED,
    /** Recusado agora. */
    REJECTED
  }

  /** Quem fez a tentativa: login e dados da requisição, para a trilha. */
  public record Client(String actor, String ip, String forwardedFor, String userAgent) {}

  /**
   * Resultado da revisão: o request (vazio se nenhum token confere), o resultado de cada ação e o status do
   * pagamento para a página.
   */
  public record Review(RequestRow request, Outcome approve, Outcome reject, String paymentStatus) {
    public boolean canApprove() {
      return approve == Outcome.OK && isCaptured(paymentStatus);
    }

    public boolean canReject() {
      return reject == Outcome.OK;
    }
  }

  private record Checked(Outcome outcome, RequestRow request, TokenRow token) {}

  private final ApprovalRepository repository;
  private final OrderPaymentReader payments;
  private final ApprovalProperties props;
  private final RejectionNotifier rejectionNotifier;
  private final TransactionTemplate tx;

  public ApprovalService(
      ApprovalRepository repository,
      OrderPaymentReader payments,
      ApprovalProperties props,
      RejectionNotifier rejectionNotifier,
      PlatformTransactionManager inboxTransactionManager) {
    this.repository = repository;
    this.payments = payments;
    this.props = props;
    this.rejectionNotifier = rejectionNotifier;
    this.tx = new TransactionTemplate(inboxTransactionManager);
    if (props.tokenSecret() == null || props.tokenSecret().length() < 32) {
      throw new IllegalStateException(
          "ACME_APPROVAL_TOKEN_SECRET ausente ou curto: defina no PC (mínimo 32 caracteres)");
    }
  }

  static boolean isCaptured(String paymentStatus) {
    return paymentStatus != null && CAPTURED_PAYMENT.contains(paymentStatus);
  }

  /** Revisão (GET): confere os dois tokens e mostra o estado. Não grava decisão. */
  public Review review(UUID requestId, String approveToken, String rejectToken, Client client) {
    Checked ap = check(requestId, approveToken, Action.APPROVE);
    Checked rj = check(requestId, rejectToken, Action.REJECT);
    RequestRow request = firstNonNull(ap.request(), rj.request());
    String paymentStatus =
        request == null ? null : payments.paymentStatus(request.orderNumber()).orElse(null);
    Review review = new Review(request, ap.outcome(), rj.outcome(), paymentStatus);
    if (request != null) {
      log(requestId, "review", "approve=" + ap.outcome() + ",reject=" + rj.outcome(), client,
          "payment_status=" + paymentStatus);
    }
    return review;
  }

  /**
   * Link de aprovação ainda utilizável: ao menos um dos dois tokens válido e não usado, com solicitação aberta.
   * Só leitura: não grava evento, para o login poder checar o link antes de enviar o código.
   */
  public boolean linkOpen(UUID requestId, String approveToken, String rejectToken) {
    return check(requestId, approveToken, Action.APPROVE).outcome() == Outcome.OK
        || check(requestId, rejectToken, Action.REJECT).outcome() == Outcome.OK;
  }

  /** Aprovação (POST): só com token válido, não usado, solicitação aberta e pagamento capturado. */
  public Outcome approve(UUID requestId, String token, Client client) {
    Checked c = check(requestId, token, Action.APPROVE);
    if (c.outcome() != Outcome.OK) {
      log(requestId, "approve", c.outcome().name(), client, null);
      return c.outcome();
    }
    String paymentStatus = payments.paymentStatus(c.request().orderNumber()).orElse(null);
    if (!isCaptured(paymentStatus)) {
      log(requestId, "approve", Outcome.PAYMENT_NOT_CAPTURED.name(), client, "payment_status=" + paymentStatus);
      return Outcome.PAYMENT_NOT_CAPTURED;
    }
    Outcome result = decide(c, requestId, client, Outcome.APPROVED, true, null);
    log(requestId, "approve", result.name(), client, null);
    return result;
  }

  /** Recusa (POST): mesmas regras de token e de solicitação aberta; não exige pagamento capturado. */
  public Outcome reject(UUID requestId, String token, String motivo, Client client) {
    Checked c = check(requestId, token, Action.REJECT);
    String note = normalizeNote(motivo, props.rejection().defaultReason());
    if (c.outcome() != Outcome.OK) {
      log(requestId, "reject", c.outcome().name(), client, note);
      return c.outcome();
    }
    Outcome result = decide(c, requestId, client, Outcome.REJECTED, false, note);
    log(requestId, "reject", result.name(), client, note);
    if (result == Outcome.REJECTED) {
      rejectionNotifier.notifyRejected(requestId, c.request().orderNumber(), note);
    }
    return result;
  }

  /**
   * Motivo da recusa: vazio usa o motivo padrão da configuração; limite de 500 caracteres. Sempre há motivo gravado,
   * para o cliente receber uma explicação mesmo quando o aprovador não escreve nada.
   */
  static String normalizeNote(String motivo, String defaultReason) {
    String t = motivo == null ? "" : motivo.trim();
    if (t.isEmpty()) {
      t = defaultReason == null ? "" : defaultReason.trim();
    }
    return t.length() > 500 ? t.substring(0, 500) : t;
  }

  /** Grava a decisão e marca o token como usado, na mesma transação. Reverte se algo já mudou. */
  private Outcome decide(Checked c, UUID requestId, Client client, Outcome target, boolean approve, String note) {
    return tx.execute(
        status -> {
          if (repository.markTokenUsed(c.token().id()) != 1) {
            status.setRollbackOnly();
            return Outcome.ALREADY_USED;
          }
          int changed =
              approve
                  ? repository.markApproved(requestId, client.actor())
                  : repository.markRejected(requestId, client.actor(), note);
          if (changed != 1) {
            status.setRollbackOnly();
            return Outcome.NOT_PENDING;
          }
          return target;
        });
  }

  private Checked check(UUID requestId, String token, Action expected) {
    Optional<Claims> claims = ApprovalTokens.verify(props.tokenSecret(), token);
    if (claims.isEmpty()) {
      return new Checked(Outcome.INVALID, null, null);
    }
    Claims cl = claims.get();
    if (!requestId.equals(cl.requestId()) || cl.action() != expected) {
      return new Checked(Outcome.INVALID, null, null);
    }
    Optional<TokenRow> stored = repository.findTokenByHash(ApprovalTokens.sha256Hex(token));
    if (stored.isEmpty() || !requestId.equals(stored.get().requestId())
        || !expected.name().equals(stored.get().action())) {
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

  private static RequestRow firstNonNull(RequestRow a, RequestRow b) {
    return a != null ? a : b;
  }

  private void log(UUID requestId, String action, String outcome, Client client, String detail) {
    UUID known = repository.findRequest(requestId).isPresent() ? requestId : null;
    repository.event(
        known,
        action,
        outcome,
        client.actor(),
        client.ip(),
        client.forwardedFor(),
        client.userAgent(),
        detail);
  }
}
