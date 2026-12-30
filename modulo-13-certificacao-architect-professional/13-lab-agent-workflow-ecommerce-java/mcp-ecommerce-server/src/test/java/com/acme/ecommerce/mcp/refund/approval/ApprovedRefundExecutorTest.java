package com.acme.ecommerce.mcp.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.refund.approval.RefundApprovalRepository.ReadyToExecute;
import com.acme.ecommerce.mcp.refund.service.RefundService;
import com.acme.ecommerce.mcp.support.ToolFailure;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Execução automática da aprovação: sucesso, espera por pagamento, falha de negócio e erro transitório. */
class ApprovedRefundExecutorTest {

  private static final ReadyToExecute ROW =
      new ReadyToExecute(UUID.fromString("44444444-4444-4444-4444-444444444444"), "10005", "cliente@example.com",
          15000, "BRL", "defect");

  private record Fixture(ApprovedRefundExecutor executor, RefundApprovalRepository repo, RefundService refunds) {}

  private static Fixture fixture() {
    RefundApprovalRepository repo = mock(RefundApprovalRepository.class);
    RefundService refunds = mock(RefundService.class);
    return new Fixture(new ApprovedRefundExecutor(repo, refunds), repo, refunds);
  }

  @Test
  void successMarksExecutedWithRefundId() throws Exception {
    Fixture f = fixture();
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenReturn(Map.of("refund_id", "r-123"));

    assertThat(f.executor().execute(ROW)).isEqualTo(ApprovedRefundExecutor.Result.EXECUTED);
    verify(f.repo()).markExecuted(ROW.id(), "r-123");
  }

  @Test
  void paymentNotCapturedWaitsAndDoesNotFail() throws Exception {
    Fixture f = fixture();
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenThrow(new ToolFailure("Refund bloqueado: pagamento na entrega ainda não confirmado (payment_status=cod_pending)"));

    assertThat(f.executor().execute(ROW)).isEqualTo(ApprovedRefundExecutor.Result.WAITING_PAYMENT);
    verify(f.repo()).markWaitingPayment(any(), any());
    verify(f.repo(), never()).markFailed(any(), any());
    verify(f.repo(), never()).markExecuted(any(), any());
  }

  @Test
  void otherBusinessErrorMarksFailedAndStops() throws Exception {
    Fixture f = fixture();
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenThrow(new ToolFailure("saldo reembolsável excedido: total=100 já_reembolsado=0 solicitado=15000"));

    assertThat(f.executor().execute(ROW)).isEqualTo(ApprovedRefundExecutor.Result.FAILED);
    verify(f.repo()).markFailed(any(), any());
    verify(f.repo(), never()).markWaitingPayment(any(), any());
  }

  @Test
  void transientErrorLeavesStateAlone() throws Exception {
    Fixture f = fixture();
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenThrow(new IllegalStateException("conexão caiu"));

    assertThat(f.executor().execute(ROW)).isEqualTo(ApprovedRefundExecutor.Result.TRANSIENT);
    verify(f.repo(), never()).markFailed(any(), any());
    verify(f.repo(), never()).markWaitingPayment(any(), any());
    verify(f.repo(), never()).markExecuted(any(), any());
  }

  @Test
  void cycleProcessesEveryReadyApproval() throws Exception {
    Fixture f = fixture();
    when(f.repo().findReadyToExecute(anyInt())).thenReturn(List.of(ROW, ROW));
    when(f.refunds().processRefund(any(), any(), anyLong(), any(), any(), isNull()))
        .thenReturn(Map.of("refund_id", "r-1"));

    f.executor().runCycle();

    verify(f.repo(), org.mockito.Mockito.times(2)).markExecuted(any(), anyString());
  }
}
