package com.acme.lab.inbox.consumer.reliability;

import java.util.UUID;

/**
 * Lançada pelo listener quando a triagem falha por motivo temporário. O error handler do Kafka
 * espera (exponencial) e reprocessa o mesmo registro, sem gastar o contador de tentativas do
 * e-mail. Esgotada a espera, o recoverer devolve o erro original ao fluxo normal (retry/DLQ).
 */
public class TransientTriageException extends RuntimeException {

  private final UUID emailId;
  private final int kafkaAttempt;
  private final transient TransientFailure failure;

  public TransientTriageException(
      UUID emailId, int kafkaAttempt, TransientFailure failure, Exception cause) {
    super("transient_triage_failure reason=" + failure.reason() + " emailId=" + emailId, cause);
    this.emailId = emailId;
    this.kafkaAttempt = kafkaAttempt;
    this.failure = failure;
  }

  public UUID emailId() {
    return emailId;
  }

  public int kafkaAttempt() {
    return kafkaAttempt;
  }

  public TransientFailure failure() {
    return failure;
  }

  /** Erro original (o que o fluxo normal de retry/DLQ deve registrar). */
  public Exception original() {
    return getCause() instanceof Exception e ? e : this;
  }
}
