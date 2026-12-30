package com.acme.ecommerce.mcp.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.refund.approval.RefundApprovalRepository.ReadyToExecute;
import com.acme.ecommerce.mcp.refund.service.RefundService;
import com.acme.ecommerce.mcp.support.ToolFailure;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Execução automática da aprovação: sucesso, espera com aviso padrão uma vez, falha e erro transitório. */
class ApprovedRefundExecutorTest {

  private static final UUID ID = UUID.fromString("44444444-4444-4444-4444-444444444444");

  private static ReadyToExecute row(boolean noticeSent) {
    return new ReadyToExecute(ID, "10005", "cliente@example.com", 15000, "BRL", "defect", noticeSent);
  }

  private record Fixture(
      ApprovedRefundExecutor executor,
      RefundApprovalRepository repo,
      RefundService refunds,
      PaymentNotConfirmedNotifier notifier,
      RefundExecutedNotifier executedNotifier) {}

  private static Fixture fixture() throws Exception {
    RefundApprovalRepository repo = mock(RefundApprovalRepository.class);
    RefundService refunds = mock(RefundService.class);
    PaymentNotConfirmedNotifier notifier = mock(PaymentNotConfirmedNotifier.class);
    RefundExecutedNotifier executedNotifier = mock(RefundExecutedNotifier.class);
    when(notifier.send(anyString(), any(), anyString(), anyLong(), anyString())).thenReturn("cf-1");
    when(executedNotifier.send(anyString(), any(), anyString(), anyLong(), anyString())).thenReturn("cf-2");
    return new Fixture(
        new ApprovedRefundExecutor(repo, refunds, notifier, executedNotifier),
        repo,
        refunds,
        notifier,
        executedNotifier);
  }

  @Test
  void successMarksExecutedWithRefundId() throws Exception {
    Fixture f = fixture();
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenReturn(Map.of("refund_id", "r-123"));

    assertThat(f.executor().execute(row(false))).isEqualTo(ApprovedRefundExecutor.Result.EXECUTED);
    verify(f.repo()).markExecuted(ID, "r-123");
    verify(f.notifier(), never()).send(any(), any(), any(), anyLong(), any());
    verify(f.executedNotifier()).send("cliente@example.com", ID, "10005", 15000L, "BRL");
  }

  @Test
  void executedNoticeFailureKeepsExecutedAndDoesNotRefundAgain() throws Exception {
    Fixture f = fixture();
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenReturn(Map.of("refund_id", "r-123"));
    when(f.executedNotifier().send(anyString(), any(), anyString(), anyLong(), anyString()))
        .thenThrow(new IllegalStateException("cloudflare fora"));

    assertThat(f.executor().execute(row(false))).isEqualTo(ApprovedRefundExecutor.Result.EXECUTED);
    verify(f.repo()).markExecuted(ID, "r-123");
    verify(f.refunds(), times(1)).processRefund(any(), any(), anyLong(), any(), any(), isNull());
  }

  @Test
  void paymentNotCapturedWaitsAndSendsStandardNoticeOnce() throws Exception {
    Fixture f = fixture();
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenThrow(new ToolFailure("Refund bloqueado: pagamento na entrega ainda não confirmado (payment_status=cod_pending)"));

    assertThat(f.executor().execute(row(false))).isEqualTo(ApprovedRefundExecutor.Result.WAITING_PAYMENT);
    verify(f.repo()).markWaitingPayment(any(), any());
    verify(f.notifier()).send("cliente@example.com", ID, "10005", 15000, "BRL");
    verify(f.repo()).markPaymentNoticeSent(ID);
    verify(f.repo(), never()).markFailed(any(), any());
  }

  @Test
  void noticeIsNotResentWhenAlreadySent() throws Exception {
    Fixture f = fixture();
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenThrow(new ToolFailure("Refund bloqueado: payment_status=pending (mapped=pending)"));

    assertThat(f.executor().execute(row(true))).isEqualTo(ApprovedRefundExecutor.Result.WAITING_PAYMENT);
    verify(f.notifier(), never()).send(any(), any(), any(), anyLong(), any());
    verify(f.repo(), never()).markPaymentNoticeSent(any());
  }

  @Test
  void failedNoticeIsRetriedNextCycleWithoutMarking() throws Exception {
    Fixture f = fixture();
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenThrow(new ToolFailure("Refund bloqueado: pagamento na entrega ainda não confirmado"));
    when(f.notifier().send(anyString(), any(), anyString(), anyLong(), anyString()))
        .thenThrow(new IllegalStateException("envio não confirmado"));

    assertThat(f.executor().execute(row(false))).isEqualTo(ApprovedRefundExecutor.Result.WAITING_PAYMENT);
    verify(f.repo(), never()).markPaymentNoticeSent(any());
  }

  @Test
  void otherBusinessErrorMarksFailedAndStops() throws Exception {
    Fixture f = fixture();
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenThrow(new ToolFailure("saldo reembolsável excedido: total=100 já_reembolsado=0 solicitado=15000"));

    assertThat(f.executor().execute(row(false))).isEqualTo(ApprovedRefundExecutor.Result.FAILED);
    verify(f.repo()).markFailed(any(), any());
    verify(f.repo(), never()).markWaitingPayment(any(), any());
    verify(f.notifier(), never()).send(any(), any(), any(), anyLong(), any());
  }

  @Test
  void transientErrorLeavesStateAlone() throws Exception {
    Fixture f = fixture();
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenThrow(new IllegalStateException("conexão caiu"));

    assertThat(f.executor().execute(row(false))).isEqualTo(ApprovedRefundExecutor.Result.TRANSIENT);
    verify(f.repo(), never()).markFailed(any(), any());
    verify(f.repo(), never()).markWaitingPayment(any(), any());
    verify(f.repo(), never()).markExecuted(any(), any());
  }

  @Test
  void cycleProcessesEveryReadyApproval() throws Exception {
    Fixture f = fixture();
    when(f.repo().findReadyToExecute(anyInt())).thenReturn(List.of(row(false), row(false)));
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenReturn(Map.of("refund_id", "r-1"));

    f.executor().runCycle();

    verify(f.repo(), times(2)).markExecuted(any(), anyString());
  }
}
