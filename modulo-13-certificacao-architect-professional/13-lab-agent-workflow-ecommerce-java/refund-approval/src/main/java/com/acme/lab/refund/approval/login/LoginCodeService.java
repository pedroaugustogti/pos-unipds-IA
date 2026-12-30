package com.acme.lab.refund.approval.login;

import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.IntUnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Regra do código de login da aprovação: gera 6 dígitos, envia ao aprovador, verifica com uso único, validade,
 * bloqueio por erros e limite de envio. Não conhece HTTP nem sessão.
 */
public final class LoginCodeService {

  private static final Logger LOG = LoggerFactory.getLogger(LoginCodeService.class);
  private static final int CODE_SPACE = 1_000_000;

  public enum SendOutcome {
    SENT,
    THROTTLED,
    FAILED
  }

  public enum VerifyOutcome {
    OK,
    INVALID,
    LOCKED
  }

  private final LoginCodeRepository repository;
  private final LoginCodeHasher hasher;
  private final IntUnaryOperator randomBelow;
  private final LoginCodeMailer mailer;
  private final ApprovalLoginProperties props;

  /** {@code randomBelow(n)} devolve um inteiro em [0, n); em produção é o {@code SecureRandom}. */
  LoginCodeService(
      LoginCodeRepository repository,
      LoginCodeHasher hasher,
      IntUnaryOperator randomBelow,
      LoginCodeMailer mailer,
      ApprovalLoginProperties props) {
    this.repository = repository;
    this.hasher = hasher;
    this.randomBelow = randomBelow;
    this.mailer = mailer;
    this.props = props;
  }

  /** Gera e envia um código novo. O anterior, se ainda válido, deixa de valer. */
  public SendOutcome sendCode(Instant now) {
    String recipient = props.recipient();
    if (recipient == null || recipient.isBlank()) {
      throw new IllegalStateException(
          "ACME_APPROVAL_LOGIN_EMAIL vazio: defina o e-mail do aprovador para receber o código de login");
    }
    long sent = repository.countSentSince(now.minus(props.sendWindow()));
    if (sent >= props.maxSendsPerWindow()) {
      LOG.info("approval_login phase=send_throttled");
      return SendOutcome.THROTTLED;
    }
    String code = format(randomBelow.applyAsInt(CODE_SPACE));
    UUID id = UUID.randomUUID();
    repository.invalidateActive(now);
    repository.insert(id, hasher.hash(id, code), now, now.plus(props.codeTtl()));
    try {
      mailer.send(recipient, code, props.codeTtl());
      LOG.info("approval_login phase=code_sent");
      return SendOutcome.SENT;
    } catch (Exception e) {
      repository.delete(id);
      LOG.warn("approval_login phase=send_failed error={}", e.getClass().getSimpleName());
      return SendOutcome.FAILED;
    }
  }

  /** Há um código ainda válido? Usado para não reenviar ao recarregar a página do link. */
  public boolean hasActiveCode(Instant now) {
    return repository.findLatestActive(now).isPresent();
  }

  /** Confere o código digitado. Um código aceito ou bloqueado não serve mais. */
  public VerifyOutcome verify(String typed, Instant now) {
    if (typed == null || !typed.matches("\\d{6}")) {
      return VerifyOutcome.INVALID;
    }
    Optional<LoginCodeRepository.StoredCode> active = repository.findLatestActive(now);
    if (active.isEmpty()) {
      return VerifyOutcome.INVALID;
    }
    LoginCodeRepository.StoredCode code = active.get();
    if (code.attempts() >= props.maxAttempts()) {
      repository.markUsed(code.id(), now);
      return VerifyOutcome.LOCKED;
    }
    if (hasher.matches(code.codeHash(), code.id(), typed)) {
      return repository.markUsed(code.id(), now) ? VerifyOutcome.OK : VerifyOutcome.INVALID;
    }
    OptionalInt attempts = repository.incrementAttempts(code.id());
    if (attempts.isPresent() && attempts.getAsInt() >= props.maxAttempts()) {
      repository.markUsed(code.id(), now);
      LOG.warn("approval_login phase=code_locked");
      return VerifyOutcome.LOCKED;
    }
    return VerifyOutcome.INVALID;
  }

  static String format(int value) {
    return String.format("%06d", value);
  }
}
