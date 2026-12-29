package com.acme.lab.hitl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class RefundGateServiceTest {

  private final RefundGateService gate =
      new RefundGateService(mock(LabProperties.class), mock(RefundPolicyService.class), new ObjectMapper());

  @Test
  void amountMustBeIntegerCents() {
    assertThat(RefundGateService.centsVal(12490)).isEqualTo(12_490);
    assertThat(RefundGateService.centsVal("12490")).isEqualTo(12_490);
    assertThat(RefundGateService.centsVal(12490.0)).isEqualTo(12_490);
    // valor em reais não pode virar 124 centavos (antes: truncava e o gate liberava como "auto")
    assertThat(RefundGateService.centsVal(124.9)).isZero();
    assertThat(RefundGateService.centsVal("abc")).isZero();
  }

  @Test
  void parseRequestReadsReasonIdAndCurrencyAndNormalizesOrder() throws Exception {
    var req =
        gate.parseRequest(
                "{\"order_id\":\"#10003\",\"amount_cents\":12490,\"reason_id\":\"defect\",\"currency\":\"brl\"}")
            .orElseThrow();

    assertThat(req.orderId()).isEqualTo("10003");
    assertThat(req.reasonId()).isEqualTo("defect");
    assertThat(req.currency()).isEqualTo("BRL");
  }

  @Test
  void invalidArgsFailClosed() {
    assertThat(gate.evaluateFromToolJson("{\"order_id\":\"10003\",\"amount_cents\":124.9,\"reason_id\":\"x\"}").canExecute())
        .isFalse();
    assertThat(gate.evaluateFromToolJson("{\"order_id\":\"../x\",\"amount_cents\":100,\"reason_id\":\"x\"}").reasonCode())
        .isEqualTo("invalid_args");
  }

  @Test
  void denialCarriesTheExactApprovalArgs() {
    String hint = RefundGateService.approvalHint(new RefundRequest("10003", 12_490, "defect", "BRL"));

    assertThat(hint)
        .contains("--order 10003")
        .contains("--amount 12490")
        .contains("--reason defect")
        .contains("--currency BRL");
  }
}
