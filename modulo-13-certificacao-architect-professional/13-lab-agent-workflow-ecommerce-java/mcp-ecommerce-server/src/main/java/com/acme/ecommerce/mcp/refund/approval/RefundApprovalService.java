package com.acme.ecommerce.mcp.refund.approval;

import com.acme.ecommerce.mcp.payments.entity.PaymentTransactionEntity;
import com.acme.ecommerce.mcp.purchase.repository.OrderItemRepository;
import com.acme.ecommerce.mcp.purchase.entity.SalesOrderEntity;
import com.acme.lab.inbox.approval.ApprovalTokens;
import com.acme.lab.inbox.approval.ApprovalTokens.Action;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pedido de aprovação humana de reembolso acima do limite.
 *
 * <p>Cria a solicitação (sem prazo), emite um token assinado de aprovar e um de recusar por destinatário e
 * envia o e-mail com o resumo. Não decide nada: aprovar ou recusar é feito no módulo refund-approval, por
 * página de confirmação e POST. Aqui só se consome uma aprovação já dada, no momento do reembolso.
 *
 * <p>Fechado por padrão: sem segredo de token, sem destinatário ou com endereço local, nada é criado.
 */
@Service
public class RefundApprovalService {

  public record Outcome(UUID requestId, boolean notified, String detail) {}

  private final RefundApprovalRepository repository;
  private final RefundApprovalNotifier notifier;
  private final RefundApprovalProperties properties;
  private final RefundApprovalSummaryBuilder summaryBuilder;
  private final OrderItemRepository items;
  private final JsonMapper json;

  public RefundApprovalService(
      RefundApprovalRepository repository,
      RefundApprovalNotifier notifier,
      RefundApprovalProperties properties,
      RefundApprovalSummaryBuilder summaryBuilder,
      OrderItemRepository items,
      JsonMapper json) {
    this.repository = repository;
    this.notifier = notifier;
    this.properties = properties;
    this.summaryBuilder = summaryBuilder;
    this.items = items;
    this.json = json;
  }

  /**
   * Garante uma solicitação aberta para estes argumentos e envia o pedido aos destinatários. Não reenvia se já foi
   * notificada; se a tentativa anterior falhou, emite tokens novos e tenta de novo.
   */
  public Outcome requestApproval(
      SalesOrderEntity order,
      List<PaymentTransactionEntity> txs,
      String orderId,
      String claimantEmail,
      long amountCents,
      String currency,
      String reasonId) {
    return requestApproval(order, txs, orderId, claimantEmail, amountCents, currency, reasonId, null, null);
  }

  /** Com o resumo do motivo; sem o e-mail de origem (ver a versão com emailId). */
  public Outcome requestApproval(
      SalesOrderEntity order,
      List<PaymentTransactionEntity> txs,
      String orderId,
      String claimantEmail,
      long amountCents,
      String currency,
      String reasonId,
      String reasonSummary) {
    return requestApproval(
        order, txs, orderId, claimantEmail, amountCents, currency, reasonId, reasonSummary, null);
  }

  /**
   * Como acima, com o resumo do motivo do cliente (do e-mail). O resumo não entra no hash dos
   * argumentos: a aprovação continua presa a pedido, cliente, valor, moeda e código do motivo.
   */
  public Outcome requestApproval(
      SalesOrderEntity order,
      List<PaymentTransactionEntity> txs,
      String orderId,
      String claimantEmail,
      long amountCents,
      String currency,
      String reasonId,
      String reasonSummary,
      UUID emailId) {
    String secret = properties.tokenSecret();
    if (secret == null || secret.isBlank()) {
      return new Outcome(null, false, "segredo de token ausente: defina ACME_APPROVAL_TOKEN_SECRET no PC");
    }
    if (properties.recipients() == null || properties.recipients().isEmpty()) {
      return new Outcome(null, false, "sem destinatários em acme.refund-approval.recipients");
    }
    if (RefundApprovalNotifier.isLocal(String.valueOf(properties.publicBaseUrl()))) {
      return new Outcome(null, false, "endereço público vazio ou localhost: defina ACME_APPROVAL_PUBLIC_BASE_URL com o domínio do túnel");
    }

    String argsHash = ApprovalTokens.argsHash(orderId, claimantEmail, amountCents, currency, reasonId);
    Optional<RefundApprovalRepository.Active> open = repository.findOpen(argsHash);
    if (open.isPresent() && "NOTIFIED".equals(open.get().status())) {
      return new Outcome(open.get().id(), true, "já notificada; nenhum e-mail novo enviado");
    }

    // Um resumo por chamada: grava na solicitação (quando nova) e é o conteúdo do e-mail.
    RefundApprovalSummary summary =
        summaryBuilder.build(
            order,
            items.findByOrderIdOrderByIdAsc(order.getId()),
            txs,
            repository.historyForOrder(order.getOrderNumber()),
            amountCents,
            currency,
            reasonId,
            reasonSummary,
            claimantEmail,
            Instant.now());
    UUID requestId;
    if (open.isPresent()) {
      requestId = open.get().id();
    } else {
      requestId = UUID.randomUUID();
      repository.insertRequest(
          requestId,
          order.getOrderNumber(),
          orderId,
          claimantEmail,
          amountCents,
          currency.toUpperCase(Locale.ROOT),
          reasonId,
          reasonSummary,
          emailId,
          argsHash,
          json.writeValueAsString(summary));
    }

    StringBuilder failures = new StringBuilder();
    int sent = 0;
    for (String recipient : properties.recipients()) {
      try {
        String recipientHash = ApprovalTokens.recipientHash(recipient);
        String approveToken = issueAndStore(secret, requestId, recipientHash, argsHash, Action.APPROVE);
        String rejectToken = issueAndStore(secret, requestId, recipientHash, argsHash, Action.REJECT);
        String pageUrl = notifier.confirmationUrl(requestId, approveToken, rejectToken);
        notifier.send(summary, requestId, recipient, pageUrl);
        sent++;
      } catch (Exception e) {
        failures.append(e.getClass().getSimpleName()).append(": ").append(e.getMessage()).append("; ");
      }
    }
    if (failures.length() == 0) {
      repository.markNotified(requestId);
      return new Outcome(requestId, true, "e-mail de aprovação enviado a " + sent + " destinatário(s)");
    }
    repository.markNotifyError(requestId, failures.toString());
    return new Outcome(requestId, false, "e-mail de aprovação não enviado (" + failures + ")");
  }

  /** Consome uma aprovação já dada para estes argumentos. Chamar antes de gravar o reembolso. */
  public boolean consumeApproval(
      String orderId, String claimantEmail, long amountCents, String currency, String reasonId) {
    return repository.consumeApproved(
        ApprovalTokens.argsHash(orderId, claimantEmail, amountCents, currency, reasonId));
  }

  /** Emite um token assinado e grava só o hash dele (e do destinatário). */
  private String issueAndStore(
      String secret, UUID requestId, String recipientHash, String argsHash, Action action) {
    String token =
        ApprovalTokens.issue(
            secret,
            new ApprovalTokens.Claims(requestId, recipientHash, argsHash, action, ApprovalTokens.newNonce()));
    repository.insertToken(
        UUID.randomUUID(), requestId, action.name(), recipientHash, ApprovalTokens.sha256Hex(token));
    return token;
  }
}
