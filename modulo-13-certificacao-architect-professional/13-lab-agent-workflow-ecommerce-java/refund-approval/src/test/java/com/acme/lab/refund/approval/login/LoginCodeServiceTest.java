package com.acme.lab.refund.approval.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.acme.lab.refund.approval.login.LoginCodeService.SendOutcome;
import com.acme.lab.refund.approval.login.LoginCodeService.VerifyOutcome;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LoginCodeServiceTest {

  private static final Instant T0 = Instant.parse("2026-12-30T12:00:00Z");
  private static final String SECRET = "segredo-de-teste-com-tamanho-suficiente";
  private static final String RECIPIENT = "aprovador@example.test";

  private final FakeRepository repo = new FakeRepository();
  private final FakeMailer mailer = new FakeMailer();
  private final ApprovalLoginProperties props =
      new ApprovalLoginProperties(RECIPIENT, Duration.ofMinutes(10), 5, 3, Duration.ofMinutes(15));

  /** Gera o valor fixo pedido por cada teste (0 a 999999). */
  private int next = 42;

  private LoginCodeService service() {
    return new LoginCodeService(repo, new LoginCodeHasher(SECRET), bound -> next, mailer, props);
  }

  @Test
  void sendsZeroPaddedSixDigitCodeAndStoresOnlyItsHash() {
    next = 42;
    assertThat(service().sendCode(T0)).isEqualTo(SendOutcome.SENT);

    assertThat(mailer.lastCode).isEqualTo("000042");
    assertThat(mailer.lastRecipient).isEqualTo(RECIPIENT);
    FakeRow row = repo.rows.get(0);
    assertThat(row.codeHash).hasSize(64).doesNotContain("000042");
    assertThat(row.expiresAt).isEqualTo(T0.plus(Duration.ofMinutes(10)));
  }

  @Test
  void correctCodeIsAcceptedOnceOnly() {
    next = 123456;
    LoginCodeService service = service();
    service.sendCode(T0);

    assertThat(service.verify("123456", T0.plusSeconds(30))).isEqualTo(VerifyOutcome.OK);
    assertThat(service.verify("123456", T0.plusSeconds(40))).isEqualTo(VerifyOutcome.INVALID);
  }

  @Test
  void wrongCodeCountsAttemptsAndLocksOnTheFifth() {
    next = 111111;
    LoginCodeService service = service();
    service.sendCode(T0);

    for (int i = 1; i <= 4; i++) {
      assertThat(service.verify("000000", T0)).isEqualTo(VerifyOutcome.INVALID);
    }
    assertThat(service.verify("000000", T0)).isEqualTo(VerifyOutcome.LOCKED);
    // Depois do bloqueio nem o código certo serve: é preciso pedir outro.
    assertThat(service.verify("111111", T0)).isEqualTo(VerifyOutcome.INVALID);
  }

  @Test
  void expiredCodeIsRejected() {
    next = 777777;
    LoginCodeService service = service();
    service.sendCode(T0);

    assertThat(service.verify("777777", T0.plus(Duration.ofMinutes(10)))).isEqualTo(VerifyOutcome.INVALID);
  }

  @Test
  void newCodeReplacesThePreviousOne() {
    LoginCodeService service = service();
    next = 1;
    service.sendCode(T0);
    next = 2;
    service.sendCode(T0.plusSeconds(60));

    assertThat(service.verify("000001", T0.plusSeconds(61))).isEqualTo(VerifyOutcome.INVALID);
    assertThat(service.verify("000002", T0.plusSeconds(61))).isEqualTo(VerifyOutcome.OK);
  }

  @Test
  void sendingIsThrottledPerWindow() {
    LoginCodeService service = service();
    assertThat(service.sendCode(T0)).isEqualTo(SendOutcome.SENT);
    assertThat(service.sendCode(T0.plusSeconds(10))).isEqualTo(SendOutcome.SENT);
    assertThat(service.sendCode(T0.plusSeconds(20))).isEqualTo(SendOutcome.SENT);
    assertThat(service.sendCode(T0.plusSeconds(30))).isEqualTo(SendOutcome.THROTTLED);
    // A janela de 15 min libera novos envios.
    assertThat(service.sendCode(T0.plus(Duration.ofMinutes(15)).plusSeconds(1))).isEqualTo(SendOutcome.SENT);
  }

  @Test
  void failedDeliveryLeavesNoUsableCode() {
    next = 555555;
    mailer.fail = true;
    LoginCodeService service = service();

    assertThat(service.sendCode(T0)).isEqualTo(SendOutcome.FAILED);
    assertThat(repo.rows).isEmpty();
    assertThat(service.verify("555555", T0)).isEqualTo(VerifyOutcome.INVALID);
  }

  @Test
  void malformedInputDoesNotConsumeAttempts() {
    next = 246810;
    LoginCodeService service = service();
    service.sendCode(T0);

    for (int i = 0; i < 10; i++) {
      assertThat(service.verify("12345", T0)).isEqualTo(VerifyOutcome.INVALID);
      assertThat(service.verify("abcdef", T0)).isEqualTo(VerifyOutcome.INVALID);
    }
    assertThat(service.verify(" 246810 ".trim(), T0)).isEqualTo(VerifyOutcome.OK);
  }

  @Test
  void refusesToSendWithoutRecipient() {
    ApprovalLoginProperties empty =
        new ApprovalLoginProperties("", Duration.ofMinutes(10), 5, 3, Duration.ofMinutes(15));
    LoginCodeService service =
        new LoginCodeService(repo, new LoginCodeHasher(SECRET), bound -> 1, mailer, empty);

    assertThatThrownBy(() -> service.sendCode(T0)).isInstanceOf(IllegalStateException.class);
    assertThat(mailer.lastCode).isNull();
  }

  @Test
  void hashDependsOnTheSecretAndTheRow() {
    UUID id = UUID.randomUUID();
    String a = new LoginCodeHasher(SECRET).hash(id, "123456");
    String b = new LoginCodeHasher("outro-segredo-de-teste-tambem-longo").hash(id, "123456");
    String c = new LoginCodeHasher(SECRET).hash(UUID.randomUUID(), "123456");

    assertThat(a).isNotEqualTo(b).isNotEqualTo(c);
    assertThat(new LoginCodeHasher(SECRET).matches(a, id, "123456")).isTrue();
    assertThat(new LoginCodeHasher(SECRET).matches(a, id, "123457")).isFalse();
  }

  @Test
  void hasherRequiresASecret() {
    assertThatThrownBy(() -> new LoginCodeHasher(" ")).isInstanceOf(IllegalStateException.class);
  }

  /** Repositório em memória com a mesma semântica da tabela (uso único, expiração, contagem de envios). */
  static final class FakeRepository implements LoginCodeRepository {
    final List<FakeRow> rows = new ArrayList<>();

    @Override
    public long countSentSince(Instant since) {
      return rows.stream().filter(r -> r.createdAt.isAfter(since)).count();
    }

    @Override
    public void invalidateActive(Instant now) {
      for (FakeRow r : rows) {
        if (r.usedAt == null && r.expiresAt.isAfter(now)) {
          r.usedAt = now;
        }
      }
    }

    @Override
    public void insert(UUID id, String codeHash, Instant createdAt, Instant expiresAt) {
      rows.add(new FakeRow(id, codeHash, createdAt, expiresAt));
    }

    @Override
    public Optional<StoredCode> findLatestActive(Instant now) {
      return rows.stream()
          .filter(r -> r.usedAt == null && r.expiresAt.isAfter(now))
          .reduce((a, b) -> b)
          .map(r -> new StoredCode(r.id, r.codeHash, r.attempts));
    }

    @Override
    public OptionalInt incrementAttempts(UUID id) {
      for (FakeRow r : rows) {
        if (r.id.equals(id) && r.usedAt == null) {
          r.attempts++;
          return OptionalInt.of(r.attempts);
        }
      }
      return OptionalInt.empty();
    }

    @Override
    public boolean markUsed(UUID id, Instant now) {
      for (FakeRow r : rows) {
        if (r.id.equals(id) && r.usedAt == null) {
          r.usedAt = now;
          return true;
        }
      }
      return false;
    }

    @Override
    public void delete(UUID id) {
      rows.removeIf(r -> r.id.equals(id));
    }
  }

  static final class FakeRow {
    final UUID id;
    final String codeHash;
    final Instant createdAt;
    final Instant expiresAt;
    int attempts;
    Instant usedAt;

    FakeRow(UUID id, String codeHash, Instant createdAt, Instant expiresAt) {
      this.id = id;
      this.codeHash = codeHash;
      this.createdAt = createdAt;
      this.expiresAt = expiresAt;
    }
  }

  static final class FakeMailer implements LoginCodeMailer {
    String lastCode;
    String lastRecipient;
    boolean fail;

    @Override
    public void send(String recipient, String code, Duration validity) throws Exception {
      if (fail) {
        throw new IllegalStateException("falha simulada");
      }
      lastRecipient = recipient;
      lastCode = code;
    }
  }
}
