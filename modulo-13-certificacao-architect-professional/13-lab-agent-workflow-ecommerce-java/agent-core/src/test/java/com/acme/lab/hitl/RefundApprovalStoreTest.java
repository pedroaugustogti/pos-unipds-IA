package com.acme.lab.hitl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RefundApprovalStoreTest {

  @TempDir Path dataDir;
  private RefundApprovalStore store;

  @BeforeEach
  void setUp() {
    LabProperties props = mock(LabProperties.class);
    when(props.dataDirPath()).thenReturn(dataDir);
    store = new RefundApprovalStore(props, new ObjectMapper());
  }

  @Test
  void approvalIsSingleUseAfterRefund() throws Exception {
    var args = new RefundRequest("10003", 12_490, "defect", "BRL");
    store.writeApproval("10003", 12_490, "defect", "BRL", "Pedro", 24);
    assertThat(store.read("10003").orElseThrow().validFor(Instant.now())).isTrue();

    assertThat(store.markConsumed(args, "rf-1")).isTrue();

    RefundApproval after = store.read("10003").orElseThrow();
    assertThat(after.consumedAt()).isNotBlank();
    assertThat(after.validFor(Instant.now())).isFalse();
    // segunda tentativa não reutiliza nem sobrescreve
    assertThat(store.markConsumed(args, "rf-2")).isFalse();
  }

  @Test
  void approvalForOtherArgsIsNotConsumed() throws Exception {
    store.writeApproval("10003", 12_490, "defect", "BRL", "Pedro", 24);

    boolean consumed = store.markConsumed(new RefundRequest("10003", 12_490, "other", "BRL"), "rf-1");

    assertThat(consumed).isFalse();
    assertThat(store.read("10003").orElseThrow().consumedAt()).isNull();
  }

  @Test
  void hashAndFileUseCanonicalOrderId() throws Exception {
    store.writeApproval("#10003", 12_490, "defect", "brl", "Pedro", 24);

    assertThat(Files.isRegularFile(dataDir.resolve("approvals").resolve("10003.json"))).isTrue();
    RefundApproval approval = store.read(" 10003 ").orElseThrow();
    assertThat(approval.argsHash())
        .isEqualTo(RefundArgsHasher.hash(new RefundRequest("10003", 12_490, "defect", "BRL")));
  }

  @Test
  void reasonWithSpacesHashesLikeTheToolArgs() throws Exception {
    store.writeApproval("10003", 12_490, " defect ", "BRL", "Pedro", 24);

    assertThat(store.read("10003").orElseThrow().argsHash())
        .isEqualTo(RefundArgsHasher.hash(new RefundRequest("10003", 12_490, "defect", "BRL")));
  }

  @Test
  void pathTraversalOrderIdIsRejected() {
    assertThat(store.read("../../secrets")).isEmpty();
    assertThatThrownBy(() -> store.writeApproval("../x", 1, "defect", "BRL", "Pedro", 24))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
