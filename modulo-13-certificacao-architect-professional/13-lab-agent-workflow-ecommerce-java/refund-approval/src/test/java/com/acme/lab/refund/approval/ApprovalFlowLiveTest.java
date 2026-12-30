package com.acme.lab.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Fluxo de aprovação contra o banco do inbox. Exige {@code -Dacme.live.approval-db=true}. Senha e segredo
 * são gerados a cada execução (não são os do PC) e nunca gravados; o status de pagamento vem de um
 * dublê, e as linhas de teste são removidas ao final.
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
  private UUID tokenId;
  private String token;

  @BeforeEach
  void fixture() {
    requestId = UUID.randomUUID();
    tokenId = UUID.randomUUID();
    String argsHash = ApprovalTokens.argsHash(orderNumber, "cliente-teste@example.invalid", 15000, "BRL", "teste-fluxo");
    token = signed(Action.APPROVE);
    jdbc.update(
        """
        INSERT INTO refund_approval_requests
          (id, order_number, amount_cents, currency, reason_id, args_hash, status, summary_json)
        VALUES (?, ?, 15000, 'BRL', 'teste-fluxo', ?, 'NOTIFIED', '{"orderNumber":"ORD-TESTE-FLUXO","orderTotal":"R$ 200,00","orderStatus":"new","paymentStatus":"paid","shipmentStatus":"pending","requestedAmount":"R$ 150,00","currency":"BRL","reasonId":"teste-fluxo","claimantMasked":"c***@example.invalid","requestedAt":"30/12/2026 10:00","items":[{"name":"Vaso azul","qty":1,"lineTotal":"R$ 200,00"}],"refunds":[],"history":[]}')
        """,
        requestId,
        orderNumber,
        argsHash);
    jdbc.update(
        """
        INSERT INTO refund_approval_tokens (id, request_id, action, recipient_hash, token_hash)
        VALUES (?, ?, 'APPROVE', ?, ?)
        """,
        tokenId,
        requestId,
        ApprovalTokens.recipientHash("aprovador@example.com"),
        ApprovalTokens.sha256Hex(token));
    when(payments.paymentStatus(any())).thenReturn(Optional.of("paid"));
  }

  @AfterEach
  void cleanup() {
    jdbc.update("DELETE FROM refund_approval_events WHERE request_id = ?", requestId);
    jdbc.update("DELETE FROM refund_approval_tokens WHERE request_id = ?", requestId);
    jdbc.update("DELETE FROM refund_approval_requests WHERE id = ?", requestId);
  }

  private String signed(Action action) {
    String argsHash = ApprovalTokens.argsHash(orderNumber, "cliente-teste@example.invalid", 15000, "BRL", "teste-fluxo");
    return ApprovalTokens.issue(
        SECRET,
        new ApprovalTokens.Claims(
            requestId, ApprovalTokens.recipientHash("aprovador@example.com"), argsHash, action, ApprovalTokens.newNonce()));
  }

  private String dbStatus() {
    return jdbc.queryForObject("SELECT status FROM refund_approval_requests WHERE id = ?", String.class, requestId);
  }

  @Test
  void reviewRequiresLogin() throws Exception {
    mvc.perform(get("/approvals/" + requestId).param("t", token)).andExpect(status().isUnauthorized());
  }

  @Test
  void openingTheLinkShowsConfirmationAndDoesNotApprove() throws Exception {
    mvc.perform(get("/approvals/" + requestId).param("t", token).with(httpBasic(USER, PASSWORD)))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Confirmar aprovação")));

    assertThat(dbStatus()).isEqualTo("NOTIFIED");
    Boolean used = jdbc.queryForObject(
        "SELECT used_at IS NOT NULL FROM refund_approval_tokens WHERE id = ?", Boolean.class, tokenId);
    assertThat(used).isFalse();
  }

  @Test
  void tokenForAnotherActionOrForgedTokenIsNotFound() throws Exception {
    String reject = signed(Action.REJECT);
    mvc.perform(get("/approvals/" + requestId).param("t", reject).with(httpBasic(USER, PASSWORD)))
        .andExpect(status().isNotFound());
    mvc.perform(get("/approvals/" + requestId).param("t", token + "x").with(httpBasic(USER, PASSWORD)))
        .andExpect(status().isNotFound());
    assertThat(dbStatus()).isEqualTo("NOTIFIED");
  }

  @Test
  void approvalViaFormIsSingleUseAndRecorded() throws Exception {
    mvc.perform(post("/approvals/" + requestId + "/approve").with(httpBasic(USER, PASSWORD))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("t", token))
        .andExpect(status().isOk());

    assertThat(dbStatus()).isEqualTo("APPROVED");
    String decidedBy = jdbc.queryForObject(
        "SELECT decided_by FROM refund_approval_requests WHERE id = ?", String.class, requestId);
    assertThat(decidedBy).isEqualTo(USER);

    mvc.perform(post("/approvals/" + requestId + "/approve").with(httpBasic(USER, PASSWORD))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("t", token))
        .andExpect(status().isConflict());

    Integer events = jdbc.queryForObject(
        "SELECT count(*) FROM refund_approval_events WHERE request_id = ? AND action = 'approve'", Integer.class, requestId);
    assertThat(events).isEqualTo(2);
  }

  @Test
  void approvalWithoutCapturedPaymentIsRefused() throws Exception {
    when(payments.paymentStatus(any())).thenReturn(Optional.of("cod_pending"));

    mvc.perform(post("/approvals/" + requestId + "/approve").with(httpBasic(USER, PASSWORD))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("t", token))
        .andExpect(status().isConflict());

    assertThat(dbStatus()).isEqualTo("NOTIFIED");
  }

  @Test
  void jsonApprovalIsRejected() throws Exception {
    mvc.perform(post("/approvals/" + requestId + "/approve").with(httpBasic(USER, PASSWORD))
            .contentType(MediaType.APPLICATION_JSON).content("{\"t\":\"" + token + "\"}"))
        .andExpect(status().isUnsupportedMediaType());
    assertThat(dbStatus()).isEqualTo("NOTIFIED");
  }
}
