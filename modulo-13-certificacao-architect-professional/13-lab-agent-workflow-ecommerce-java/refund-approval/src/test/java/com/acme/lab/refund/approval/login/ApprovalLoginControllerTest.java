package com.acme.lab.refund.approval.login;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ApprovalLoginControllerTest {

  private static final String ID = "6f1c2b3a-4d5e-4f60-8172-93a4b5c6d7e8";

  @Test
  void acceptsTheApprovalPageWithItsTokens() {
    String next = "/approvals/" + ID + "?a=abc_DEF-123.x&r=xyz~9";
    assertThat(ApprovalLoginController.safeNext(next)).contains(next);
  }

  // Tokens reais do e-mail: base64url de ~300 caracteres cada, então a query passa de 600.
  @Test
  void acceptsAnApprovalLinkWithRealSizedTokens() {
    String token = "A".repeat(300) + "." + "B".repeat(43);
    String next = "/approvals/" + ID + "?a=" + token + "&r=" + token.replace("A", "C");
    assertThat(next.length()).isGreaterThan(600);
    assertThat(ApprovalLoginController.safeNext(next)).contains(next);
  }

  @Test
  void stillRejectsAbsurdlyLongDestinations() {
    String next = "/approvals/" + ID + "?a=" + "A".repeat(2100);
    assertThat(ApprovalLoginController.safeNext(next)).isEmpty();
  }

  @Test
  void rejectsAnythingThatIsNotAnApprovalPage() {
    assertThat(ApprovalLoginController.safeNext(null)).isEmpty();
    assertThat(ApprovalLoginController.safeNext("")).isEmpty();
    assertThat(ApprovalLoginController.safeNext("//evil.example/approvals/" + ID)).isEmpty();
    assertThat(ApprovalLoginController.safeNext("https://evil.example/approvals/" + ID)).isEmpty();
    assertThat(ApprovalLoginController.safeNext("/approvals/nao-e-uuid?a=x")).isEmpty();
    assertThat(ApprovalLoginController.safeNext("/approvals/" + ID + "/approve")).isEmpty();
    assertThat(ApprovalLoginController.safeNext("/approvals/" + ID + "?a=<script>")).isEmpty();
  }

  @Test
  void escapesEveryValueOnTheLoginPages() {
    String page = LoginPages.codeEntry("/approvals/" + ID + "?a=\"><x>", "<b>oi</b>");
    assertThat(page).doesNotContain("<b>oi</b>").doesNotContain("\"><x>");
    assertThat(page).contains("&lt;b&gt;oi&lt;/b&gt;");
  }
}
