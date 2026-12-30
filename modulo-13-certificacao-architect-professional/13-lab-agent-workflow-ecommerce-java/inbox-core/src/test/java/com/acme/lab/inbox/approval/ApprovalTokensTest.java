package com.acme.lab.inbox.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.acme.lab.inbox.approval.ApprovalTokens.Action;
import com.acme.lab.inbox.approval.ApprovalTokens.Claims;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ApprovalTokensTest {

  // Segredo de teste gerado a cada execução (não é o segredo real do PC).
  private static final String SECRET = UUID.randomUUID() + UUID.randomUUID().toString();

  private static Claims claims(Action action) {
    return new Claims(
        UUID.fromString("33333333-3333-3333-3333-333333333333"),
        ApprovalTokens.recipientHash("Aprovador@Example.com "),
        ApprovalTokens.argsHash("10005", "cliente@example.com", 15000, "BRL", "defect"),
        action,
        ApprovalTokens.newNonce());
  }

  @Test
  void issuedTokenVerifiesAndKeepsClaims() {
    Claims c = claims(Action.APPROVE);
    String token = ApprovalTokens.issue(SECRET, c);

    assertThat(ApprovalTokens.verify(SECRET, token)).contains(c);
  }

  @Test
  void tamperedPayloadOrWrongSecretIsRejected() {
    String token = ApprovalTokens.issue(SECRET, claims(Action.APPROVE));
    String tampered = "x" + token.substring(1);

    assertThat(ApprovalTokens.verify(SECRET, tampered)).isEmpty();
    assertThat(ApprovalTokens.verify(SECRET + "-outro", token)).isEmpty();
    assertThat(ApprovalTokens.verify(SECRET, "lixo")).isEmpty();
    assertThat(ApprovalTokens.verify(SECRET, null)).isEmpty();
  }

  @Test
  void recipientIsStoredAsNormalizedHash() {
    assertThat(ApprovalTokens.recipientHash(" Aprovador@Example.com"))
        .isEqualTo(ApprovalTokens.recipientHash("aprovador@example.com"))
        .hasSize(64);
  }

  @Test
  void shortSecretIsRefused() {
    assertThatThrownBy(() -> ApprovalTokens.issue("curto", claims(Action.APPROVE)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ACME_APPROVAL_TOKEN_SECRET");
  }
}
