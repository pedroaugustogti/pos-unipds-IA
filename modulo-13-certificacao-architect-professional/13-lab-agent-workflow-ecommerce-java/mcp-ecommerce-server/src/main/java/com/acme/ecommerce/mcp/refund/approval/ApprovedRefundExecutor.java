package com.acme.ecommerce.mcp.refund.approval;

import com.acme.ecommerce.mcp.refund.approval.RefundApprovalRepository.ReadyToExecute;
import com.acme.ecommerce.mcp.refund.service.RefundService;
import com.acme.ecommerce.mcp.support.ToolFailure;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Executa sozinho o reembolso já aprovado, sem disparo manual.
 *
 * <p>Usa o mesmo {@link RefundService#processRefund} de sempre, então valem as mesmas regras: pagamento
 * capturado (cod_pending é recusado), ownership e saldo reembolsável. A aprovação é consumida (uso único)
 * pelo próprio processRefund ao gravar o reembolso.
 *
 * <ul>
 *   <li>Sucesso: EXECUTED, com o refund_id.
 *   <li>Pagamento ainda não capturado: WAITING_PAYMENT, envia o aviso padrão ao cliente (uma vez) e tenta de novo
 *       no próximo ciclo.
 *   <li>Outro erro de negócio: FAILED, sem repetir sozinho.
 *   <li>Erro transitório (banco ou envio): sem mudar o estado; tenta de novo no próximo ciclo.
 * </ul>
 */
@Component
@ConditionalOnProperty(name = "acme.refund-approval.execution-enabled", havingValue = "true", matchIfMissing = true)
public class ApprovedRefundExecutor {

  private static final Logger log = LoggerFactory.getLogger(ApprovedRefundExecutor.class);
  static final int BATCH = 20;
  static final String WAITING_PREFIX = "Refund bloqueado";

  public enum Result {
    EXECUTED,
    WAITING_PAYMENT,
    FAILED,
    TRANSIENT
  }

  private final RefundApprovalRepository repository;
  private final RefundService refunds;
  private final PaymentNotConfirmedNotifier notifier;
  private final RefundExecutedNotifier executedNotifier;

  public ApprovedRefundExecutor(
      RefundApprovalRepository repository,
      RefundService refunds,
      PaymentNotConfirmedNotifier notifier,
      RefundExecutedNotifier executedNotifier) {
    this.repository = repository;
    this.refunds = refunds;
    this.notifier = notifier;
    this.executedNotifier = executedNotifier;
  }

  @Scheduled(fixedDelayString = "${acme.refund-approval.execution-interval-ms:30000}")
  public void runCycle() {
    try {
      for (ReadyToExecute row : repository.findReadyToExecute(BATCH)) {
        execute(row);
      }
    } catch (RuntimeException e) {
      log.warn("ciclo de execução de aprovações falhou (tenta de novo): {}", e.getClass().getSimpleName());
    }
  }

  /** Executa uma aprovação. Sem dados pessoais nos logs: só o id da solicitação e o resultado. */
  public Result execute(ReadyToExecute row) {
    try {
      Map<String, Object> out =
          refunds.processRefund(
              row.orderRef(), row.claimantEmail(), row.amountCents(), row.currency(), row.reasonId(), null);
      String refundId = String.valueOf(out.get("refund_id"));
      repository.markExecuted(row.id(), refundId);
      log.info("aprovacao {} executada, refund {}", row.id(), refundId);
      closeEmail(row);
      noticeExecuted(row);
      return Result.EXECUTED;
    } catch (ToolFailure e) {
      String message = e.getMessage() == null ? "erro" : e.getMessage();
      if (message.startsWith(WAITING_PREFIX)) {
        repository.markWaitingPayment(row.id(), message);
        noticeOnce(row);
        log.info("aprovacao {} aguarda pagamento capturado", row.id());
        return Result.WAITING_PAYMENT;
      }
      repository.markFailed(row.id(), message);
      log.warn("aprovacao {} falhou: {}", row.id(), message);
      return Result.FAILED;
    } catch (RuntimeException e) {
      log.warn("aprovacao {} com erro transitório (tenta de novo): {}", row.id(), e.getClass().getSimpleName());
      return Result.TRANSIENT;
    }
  }

  /** Fecha o e-mail de entrada do caso (AWAITING_APPROVAL → RESOLVED). Falha só vai para o log. */
  private void closeEmail(ReadyToExecute row) {
    try {
      int closed = repository.resolveEmailForRequest(row.id());
      log.info("aprovacao {}: e-mail de entrada fechado ({} linha)", row.id(), closed);
    } catch (RuntimeException e) {
      log.warn("aprovacao {}: e-mail de entrada não fechado: {}", row.id(), e.getClass().getSimpleName());
    }
  }

  /**
   * Aviso ao cliente de que o reembolso foi realizado. Uma tentativa, logo após a execução: a solicitação já está
   * EXECUTED, então falha de envio é registrada no log e não reexecuta o reembolso.
   */
  private void noticeExecuted(ReadyToExecute row) {
    try {
      executedNotifier.send(row.claimantEmail(), row.id(), row.orderRef(), row.amountCents(), row.currency());
      log.info("aprovacao {}: aviso de reembolso realizado enviado", row.id());
    } catch (Exception e) {
      log.warn("aprovacao {}: aviso de reembolso realizado não enviado: {}", row.id(), e.getClass().getSimpleName());
    }
  }

  /** Aviso padrão uma única vez por solicitação. Falha de envio fica para o próximo ciclo. */
  private void noticeOnce(ReadyToExecute row) {
    if (row.noticeSent()) {
      return;
    }
    try {
      notifier.send(row.claimantEmail(), row.id(), row.orderRef(), row.amountCents(), row.currency());
      repository.markPaymentNoticeSent(row.id());
      log.info("aprovacao {}: aviso de pagamento não confirmado enviado", row.id());
    } catch (Exception e) {
      log.warn("aprovacao {}: aviso de pagamento não enviado (tenta de novo): {}", row.id(), e.getClass().getSimpleName());
    }
  }
}
