package com.acme.lab.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.acme.lab.inbox.approval.ApprovalTokens;
import com.acme.lab.inbox.approval.ApprovalTokens.Action;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Fluxo de aprovar e recusar contra o banco do inbox. Exige {@code -Dacme.live.approval-db=true}. Senha e
 * segredo são gerados a cada execução (não são os do PC) e nunca gravados; o status de pagamento vem de um
 * dublê; as linhas de teste são removidas ao final.
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "acme.live.approval-db", matches = "true")
class ApprovalFlowLiveTest {

  private static final String USER = "aprovador";
  private static final String PASSWORD = UUID.randomUUID().toString();
  private static final String SECRET = UUID.randomUUID() + UUID.randomUUID().toString();

  @DynamicPropertySource
  static void props(DynamicPropertyRegistry registry) {
    registry.add("acme.approval.password", () -> PASSWORD);
    registry.add("acme.approval.token-secret", () -> SECRET);
  }

  @MockitoBean private OrderPaymentReader payments;
  @Autowired private MockMvc mvc;
  @Autowired @Qualifier("inboxJdbc") private JdbcTemplate jdbc;

  private final String orderNumber = "ORD-TESTE-FLUXO-" + System.nanoTime();
  private UUID requestId;
  private UUID approveTokenId;
  private UUID rejectTokenId;
  private String approveToken;
  private String rejectToken;

  @BeforeEach
  void fixture() {
    requestId = UUID.randomUUID();
    approveTokenId = UUID.randomUUID();
    rejectTokenId = UUID.randomUUID();
    String argsHash = argsHash();
    approveToken = signed(Action.APPROVE);
    rejectToken = signed(Action.REJECT);
    jdbc.update(
        """
        INSERT INTO refund_approval_requests
          (id, order_number, amount_cents, currency, reason_id, args_hash, status, summary_json)
        VALUES (?, ?, 15000, 'BRL', 'teste-fluxo', ?, 'NOTIFIED', ?)
        """,
        requestId,
        orderNumber,
        argsHash,
        "{\"orderNumber\":\"" + orderNumber + "\",\"orderTotal\":\"R$ 200,00\",\"orderStatus\":\"new\","
            + "\"paymentStatus\":\"paid\",\"shipmentStatus\":\"pending\",\"requestedAmount\":\"R$ 150,00\","
            + "\"currency\":\"BRL\",\"reasonId\":\"teste-fluxo\",\"claimantMasked\":\"c***@example.invalid\","
            + "\"requestedAt\":\"30/12/2026 10:00\",\"items\":[{\"name\":\"Vaso azul\",\"qty\":1,\"lineTotal\":\"R$ 200,00\"}],"
            + "\"refunds\":[],\"history\":[]}");
    insertToken(approveTokenId, "APPROVE", approveToken);
    insertToken(rejectTokenId, "REJECT", rejectToken);
    when(payments.paymentStatus(any())).thenReturn(Optional.of("paid"));
  }

  @AfterEach
  void cleanup() {
    jdbc.update("DELETE FROM refund_approval_events WHERE request_id = ?", requestId);
    jdbc.update("DELETE FROM refund_approval_tokens WHERE request_id = ?", requestId);
    jdbc.update("DELETE FROM refund_approval_requests WHERE id = ?", requestId);
  }

  private void insertToken(UUID tokenId, String action, String token) {
    jdbc.update(
        """
        INSERT INTO refund_approval_tokens (id, request_id, action, recipient_hash, token_hash)
        VALUES (?, ?, ?, ?, ?)
        """,
        tokenId,
        requestId,
        action,
        ApprovalTokens.recipientHash("aprovador@example.com"),
        ApprovalTokens.sha256Hex(token));
  }

  private String argsHash() {
    return ApprovalTokens.argsHash(orderNumber, "cliente-teste@example.invalid", 15000, "BRL", "teste-fluxo");
  }

  private String signed(Action action) {
    return ApprovalTokens.issue(
        SECRET,
        new ApprovalTokens.Claims(
            requestId, ApprovalTokens.recipientHash("aprovador@example.com"), argsHash(), action,
            ApprovalTokens.newNonce()));
  }

  private String dbStatus() {
    return jdbc.queryForObject("SELECT status FROM refund_approval_requests WHERE id = ?", String.class, requestId);
  }

  private boolean used(UUID tokenId) {
    return Boolean.TRUE.equals(jdbc.queryForObject(
        "SELECT used_at IS NOT NULL FROM refund_approval_tokens WHERE id = ?", Boolean.class, tokenId));
  }

  @Test
  void reviewRequiresLogin() throws Exception {
    mvc.perform(get("/approvals/" + requestId).param("a", approveToken).param("r", rejectToken))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void openingTheLinkShowsBothButtonsWithConfirmationAndDoesNotDecide() throws Exception {
    mvc.perform(get("/approvals/" + requestId).param("a", approveToken).param("r", rejectToken)
            .with(user(USER).roles("APPROVER")))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Aprovar reembolso")))
        .andExpect(content().string(containsString("Recusar reembolso")))
        .andExpect(content().string(containsString("onsubmit=\"return confirm(")));

    assertThat(dbStatus()).isEqualTo("NOTIFIED");
    assertThat(used(approveTokenId)).isFalse();
    assertThat(used(rejectTokenId)).isFalse();
  }

  @Test
  void forgedOrCrossActionTokensAreNotFound() throws Exception {
    // Tokens trocados de posição: nenhum confere com a ação da sua posição, então a página não existe.
    mvc.perform(get("/approvals/" + requestId).param("a", rejectToken).param("r", approveToken)
            .with(user(USER).roles("APPROVER")))
        .andExpect(status().isNotFound());
    mvc.perform(get("/approvals/" + requestId).param("a", approveToken + "x").param("r", "x")
            .with(user(USER).roles("APPROVER")))
        .andExpect(status().isNotFound());
    assertThat(dbStatus()).isEqualTo("NOTIFIED");
  }

  @Test
  void approvalViaFormIsSingleUseAndRecorded() throws Exception {
    mvc.perform(post("/approvals/" + requestId + "/approve").with(user(USER).roles("APPROVER"))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("t", approveToken))
        .andExpect(status().isOk());

    assertThat(dbStatus()).isEqualTo("APPROVED");
    assertThat(used(approveTokenId)).isTrue();
    String decidedBy = jdbc.queryForObject(
        "SELECT decided_by FROM refund_approval_requests WHERE id = ?", String.class, requestId);
    assertThat(decidedBy).isEqualTo(USER);

    mvc.perform(post("/approvals/" + requestId + "/approve").with(user(USER).roles("APPROVER"))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("t", approveToken))
        .andExpect(status().isConflict());
  }

  @Test
  void rejectionViaFormEndsTheRequestAndAnyLaterApprovalFails() throws Exception {
    mvc.perform(post("/approvals/" + requestId + "/reject").with(user(USER).roles("APPROVER"))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("t", rejectToken)
            .param("motivo", "Produto fora da política de troca"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Reembolso recusado")));

    assertThat(dbStatus()).isEqualTo("REJECTED");
    String note = jdbc.queryForObject(
        "SELECT decision_note FROM refund_approval_requests WHERE id = ?", String.class, requestId);
    assertThat(note).isEqualTo("Produto fora da política de troca");
    String eventDetail = jdbc.queryForObject(
        "SELECT detail FROM refund_approval_events WHERE request_id = ? AND action = 'reject' AND outcome = 'REJECTED'",
        String.class, requestId);
    assertThat(eventDetail).isEqualTo("Produto fora da política de troca");
    assertThat(used(rejectTokenId)).isTrue();

    mvc.perform(post("/approvals/" + requestId + "/approve").with(user(USER).roles("APPROVER"))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("t", approveToken))
        .andExpect(status().isConflict());
    assertThat(dbStatus()).isEqualTo("REJECTED");
  }

  @Test
  void rejectionDoesNotNeedCapturedPayment() throws Exception {
    when(payments.paymentStatus(any())).thenReturn(Optional.of("cod_pending"));

    mvc.perform(post("/approvals/" + requestId + "/reject").with(user(USER).roles("APPROVER"))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("t", rejectToken))
        .andExpect(status().isOk());
    assertThat(dbStatus()).isEqualTo("REJECTED");
  }

  @Test
  void approvalWithoutCapturedPaymentIsRefused() throws Exception {
    when(payments.paymentStatus(any())).thenReturn(Optional.of("cod_pending"));

    mvc.perform(post("/approvals/" + requestId + "/approve").with(user(USER).roles("APPROVER"))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("t", approveToken))
        .andExpect(status().isConflict());

    assertThat(dbStatus()).isEqualTo("NOTIFIED");
  }

  @Test
  void jsonDecisionIsRejected() throws Exception {
    mvc.perform(post("/approvals/" + requestId + "/reject").with(user(USER).roles("APPROVER"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"t\":\"" + rejectToken + "\"}"))
        .andExpect(status().isUnsupportedMediaType());
    assertThat(dbStatus()).isEqualTo("NOTIFIED");
  }
}
